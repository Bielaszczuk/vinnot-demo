package com.vinnot.wine.infrastructure.source;

import com.vinnot.wine.application.port.out.CatalogSourcePagePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads the pages a catalog researcher cites (#568) so their text can be checked, guarding the outbound request
 * against server-side request forgery: only https on the default port, no credentials in the address, every address
 * the host resolves to must be public (no loopback, private, link-local, carrier-grade NAT, multicast, unique-local
 * or reserved range), and every redirect hop (at most {@code max-redirects}) is checked the same way before it is
 * followed. Connect time, the whole response time and the body size are bounded (a larger page is skipped), only HTML
 * and plain text are read, and the result is the page's title and its text without tags. The HTTP client resolves the
 * host again right after the check; the page text only feeds the verification and the stored title, never a response
 * body. Nothing here throws: a page that cannot be read safely is empty.
 */
@Component
public class SafeCatalogSourcePageFetcher implements CatalogSourcePagePort {

    private static final Logger LOG = LoggerFactory.getLogger(SafeCatalogSourcePageFetcher.class);
    private static final int HTTPS_PORT = 443;
    private static final int HTTP_OK = 200;
    private static final int HTTP_REDIRECT_MIN = 300;
    private static final int HTTP_REDIRECT_MAX = 399;
    private static final int MAX_TITLE_CHARS = 300;
    private static final Set<String> TEXT_TYPES = Set.of("text/html", "text/plain", "application/xhtml+xml");
    private static final Pattern TITLE = Pattern.compile("(?is)<title[^>]*>(.*?)</title>");
    private static final Pattern HIDDEN = Pattern.compile(
            "(?is)<(script|style|noscript|template|svg|head)\\b[^>]*>.*?</\\1\\s*>|<!--.*?-->");
    private static final Pattern TAG = Pattern.compile("(?s)<[^>]*>");
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#(x[0-9a-fA-F]{1,6}|[0-9]{1,7});");
    private static final Pattern ACCENT_ENTITY = Pattern.compile("&([a-zA-Z])(acute|grave|circ|tilde|uml|cedil|ring);");
    private static final Pattern NAMED_ENTITY = Pattern.compile("&([a-zA-Z]+);");
    private static final Map<String, String> NAMED = Map.of("amp", "&", "lt", "<", "gt", ">", "quot", "\"",
            "apos", "'", "nbsp", " ", "deg", "°", "ndash", "-", "mdash", "-", "szlig", "ss");
    private static final Pattern CHARSET = Pattern.compile("(?i)charset=\"?([a-z0-9_.:-]+)");
    private static final int BYTE_MASK = 0xFF;
    private static final int HEX_RADIX = 16;
    /**
     * Ranges that are never fetched, beyond what {@link InetAddress} already reports as local or multicast. IPv6
     * forms that embed an IPv4 address (IPv4-compatible {@code ::/96}, NAT64, 6to4 and Teredo) are refused whole,
     * since they could reach an internal IPv4 host.
     */
    private static final List<Block> BLOCKED = Stream.of("0.0.0.0/8", "100.64.0.0/10", "192.0.0.0/24",
            "192.0.2.0/24", "198.18.0.0/15", "198.51.100.0/24", "203.0.113.0/24", "240.0.0.0/4", "fc00::/7",
            "::/96", "64:ff9b::/96", "2001::/32", "2001:db8::/32", "2002::/16").map(Block::parse).toList();
    private static final String USER_AGENT = "Mozilla/5.0 (compatible; CatalogSourceCheck/1.0)";

    /** Resolves a host name to its addresses; replaced in tests. */
    interface Resolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    /** Sends one GET without following redirects and reads at most {@code maxBytes} of the body; replaced in tests. */
    interface Transport {
        Response get(URI uri, Duration timeout, int maxBytes) throws IOException, InterruptedException;
    }

    /** A response: status, Location and Content-Type headers (null when absent) and the body read so far. */
    record Response(int status, String location, String contentType, byte[] body) {
    }

    private final Resolver resolver;
    private final Transport transport;
    private final Duration readTimeout;
    private final int maxBytes;
    private final int maxRedirects;

    @Autowired
    public SafeCatalogSourcePageFetcher(
            @Value("${app.catalog-suggestions.sources.connect-timeout:5s}") Duration connectTimeout,
            @Value("${app.catalog-suggestions.sources.read-timeout:5s}") Duration readTimeout,
            @Value("${app.catalog-suggestions.sources.max-bytes:1572864}") int maxBytes,
            @Value("${app.catalog-suggestions.sources.max-redirects:3}") int maxRedirects) {
        this(InetAddress::getAllByName, httpTransport(connectTimeout), readTimeout, maxBytes, maxRedirects);
    }

    SafeCatalogSourcePageFetcher(Resolver resolver, Transport transport, Duration readTimeout, int maxBytes,
                                 int maxRedirects) {
        if (maxBytes < 1 || maxRedirects < 0) {
            throw new IllegalArgumentException("Source fetches need a positive size bound and no negative redirects");
        }
        this.resolver = resolver;
        this.transport = transport;
        this.readTimeout = readTimeout;
        this.maxBytes = maxBytes;
        this.maxRedirects = maxRedirects;
    }

    @Override
    public Optional<SourcePage> fetch(String url) {
        try {
            URI uri = URI.create(Objects.requireNonNull(url).strip());
            for (int hop = 0; hop <= maxRedirects; hop++) {
                if (!allowed(uri)) {
                    return Optional.empty();
                }
                Response response = transport.get(uri, readTimeout, maxBytes);
                if (response.status() >= HTTP_REDIRECT_MIN && response.status() <= HTTP_REDIRECT_MAX
                        && Objects.nonNull(response.location())) {
                    uri = uri.resolve(response.location().strip());
                    continue;
                }
                return response.status() == HTTP_OK ? page(uri, response) : Optional.empty();
            }
        } catch (IOException | RuntimeException exception) {
            LOG.debug("Catalog source unavailable: {}", exception.getClass().getSimpleName());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        return Optional.empty();
    }

    /** True for an https address on the default port without credentials whose host resolves to public addresses. */
    private boolean allowed(URI uri) throws UnknownHostException {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || Objects.isNull(uri.getHost())
                || Objects.nonNull(uri.getRawUserInfo()) || (uri.getPort() != -1 && uri.getPort() != HTTPS_PORT)) {
            return false;
        }
        InetAddress[] addresses = resolver.resolve(uri.getHost());
        if (addresses.length == 0) {
            return false;
        }
        for (InetAddress address : addresses) {
            if (!isPublic(address)) {
                return false;
            }
        }
        return true;
    }

    /** False for loopback, private, link-local, carrier-grade NAT, multicast, unique-local and reserved addresses. */
    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = address.getAddress();
        return BLOCKED.stream().noneMatch(block -> block.contains(bytes));
    }

    /** An address block: its network address and the number of leading bits that define it. */
    private record Block(byte[] network, int prefix) {

        static Block parse(String cidr) {
            String[] parts = cidr.split("/");
            try {
                return new Block(InetAddress.getByName(parts[0]).getAddress(), Integer.parseInt(parts[1]));
            } catch (UnknownHostException invalid) {
                throw new IllegalStateException("Invalid address block " + cidr, invalid);
            }
        }

        boolean contains(byte[] address) {
            if (address.length != network.length) {
                return false;
            }
            int whole = prefix / Byte.SIZE;
            int rest = prefix % Byte.SIZE;
            if (!Arrays.equals(address, 0, whole, network, 0, whole)) {
                return false;
            }
            int mask = (BYTE_MASK << (Byte.SIZE - rest)) & BYTE_MASK;
            return rest == 0 || (address[whole] & mask) == (network[whole] & mask);
        }
    }

    private Optional<SourcePage> page(URI uri, Response response) {
        String type = Objects.requireNonNullElse(response.contentType(), "").toLowerCase(Locale.ROOT);
        String mime = type.split(";", 2)[0].strip();
        if (!TEXT_TYPES.contains(mime)) {
            return Optional.empty();
        }
        String body = new String(response.body(), charset(type));
        if ("text/plain".equals(mime)) {
            return Optional.of(new SourcePage(uri.toString(), null, collapse(body)));
        }
        Matcher title = TITLE.matcher(body);
        String pageTitle = title.find() ? collapse(decode(TAG.matcher(title.group(1)).replaceAll(" "))) : "";
        String text = collapse(decode(TAG.matcher(HIDDEN.matcher(body).replaceAll(" ")).replaceAll(" ")));
        return Optional.of(new SourcePage(uri.toString(),
                pageTitle.isEmpty() ? null : pageTitle.substring(0, Math.min(pageTitle.length(), MAX_TITLE_CHARS)),
                text));
    }

    private static Charset charset(String contentType) {
        Matcher declared = CHARSET.matcher(contentType);
        if (declared.find()) {
            try {
                return Charset.forName(declared.group(1));
            } catch (IllegalArgumentException unsupported) {
                return StandardCharsets.UTF_8;
            }
        }
        return StandardCharsets.UTF_8;
    }

    /** Decodes numeric entities, accented-letter entities (to the bare letter) and a few common named ones. */
    static String decode(String html) {
        String text = NUMERIC_ENTITY.matcher(html).replaceAll(match -> {
            String code = match.group(1);
            int value = code.startsWith("x") || code.startsWith("X")
                    ? Integer.parseInt(code.substring(1), HEX_RADIX) : Integer.parseInt(code);
            return Character.isValidCodePoint(value) ? Matcher.quoteReplacement(Character.toString(value)) : " ";
        });
        text = ACCENT_ENTITY.matcher(text).replaceAll("$1");
        return NAMED_ENTITY.matcher(text).replaceAll(match ->
                Matcher.quoteReplacement(NAMED.getOrDefault(match.group(1).toLowerCase(Locale.ROOT), " ")));
    }

    private static String collapse(String text) {
        return text.replaceAll("\\s+", " ").strip();
    }

    private static Transport httpTransport(Duration connectTimeout) {
        HttpClient client = HttpClient.newBuilder().connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        return (uri, timeout, limit) -> {
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(timeout).GET()
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.8")
                    .header("Accept-Language", "es,en;q=0.8")
                    .build();
            // The deadline covers the body download too; a body over the limit fails instead of being read on.
            CompletableFuture<HttpResponse<byte[]>> pending = client.sendAsync(request,
                    HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), limit));
            try {
                HttpResponse<byte[]> response = pending.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
                return new Response(response.statusCode(), response.headers().firstValue("Location").orElse(null),
                        response.headers().firstValue("Content-Type").orElse(null), response.body());
            } catch (ExecutionException | TimeoutException failure) {
                pending.cancel(true);
                throw new IOException("Catalog source request failed", failure);
            }
        };
    }
}
