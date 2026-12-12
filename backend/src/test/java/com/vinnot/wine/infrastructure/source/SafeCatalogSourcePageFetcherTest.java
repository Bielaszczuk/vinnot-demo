package com.vinnot.wine.infrastructure.source;

import com.vinnot.wine.application.port.out.CatalogSourcePagePort.SourcePage;
import com.vinnot.wine.infrastructure.source.SafeCatalogSourcePageFetcher.Response;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SafeCatalogSourcePageFetcherTest {

    private static final String PAGE = "https://www.patagonianwines.com.ar/piedra-parada";
    private final Map<String, String> dns = new HashMap<>(Map.of("www.patagonianwines.com.ar", "200.58.112.10",
            "tienda.example.com", "93.184.216.34"));
    private final Map<String, Response> responses = new HashMap<>();
    private final List<URI> requested = new ArrayList<>();

    @Test
    void readsTheTitleAndTheTextOfAPublicHtmlPage() {
        html(PAGE, "text/html; charset=UTF-8", """
                <html><head><title> Piedra Parada &ndash; Red Blend </title><style>p{color:red}</style></head>
                <body><script>var grapes = "Malbec";</script><!-- hidden: Syrah -->
                <h1>Piedra&nbsp;Parada</h1><p>70% Merlot y 30&#37; Pinot Noir, vi&ntilde;edos a 350&#x20;m &amp; m&aacute;s</p>
                <svg><text>Cabernet</text></svg></body></html>""");

        Optional<SourcePage> page = fetcher().fetch(PAGE);

        assertThat(page).isPresent();
        assertThat(page.get().url()).isEqualTo(PAGE);
        assertThat(page.get().title()).isEqualTo("Piedra Parada - Red Blend");
        assertThat(page.get().text()).isEqualTo("Piedra Parada 70% Merlot y 30% Pinot Noir, vinedos a 350 m & mas");
    }

    @Test
    void readsPlainTextInItsDeclaredCharsetAndAPageWithoutTitle() {
        responses.put(PAGE, new Response(200, null, "text/plain; charset=ISO-8859-1",
                "Viñedos a 1.100 m".getBytes(StandardCharsets.ISO_8859_1)));
        assertThat(fetcher().fetch(PAGE)).contains(new SourcePage(PAGE, null, "Viñedos a 1.100 m"));

        html(PAGE, "application/xhtml+xml; charset=unknown-charset", "<p>Malbec</p>");
        assertThat(fetcher().fetch(PAGE)).contains(new SourcePage(PAGE, null, "Malbec"));
    }

    @Test
    void followsAtMostThreeRedirectsCheckingEveryHop() {
        responses.put(PAGE, new Response(301, "/vinos/piedra", null, new byte[0]));
        html("https://www.patagonianwines.com.ar/vinos/piedra", "text/html", "<p>Piedra Parada</p>");
        assertThat(fetcher().fetch(PAGE)).map(SourcePage::url).contains("https://www.patagonianwines.com.ar/vinos/piedra");

        responses.put(PAGE, new Response(302, "https://internal.example.com/admin", null, new byte[0]));
        dns.put("internal.example.com", "10.0.0.5");
        requested.clear();
        assertThat(fetcher().fetch(PAGE)).isEmpty();
        assertThat(requested).as("a redirect to a private address is never requested").hasSize(1);

        for (int hop = 0; hop < 4; hop++) {
            responses.put("https://www.patagonianwines.com.ar/" + hop, new Response(307,
                    "https://www.patagonianwines.com.ar/" + (hop + 1), null, new byte[0]));
        }
        html("https://www.patagonianwines.com.ar/4", "text/html", "<p>too far</p>");
        requested.clear();
        assertThat(fetcher().fetch("https://www.patagonianwines.com.ar/0")).isEmpty();
        assertThat(requested).hasSize(4);
    }

    @Test
    void neverRequestsAnAddressThatIsNotPublicHttps() {
        dns.put("localhost.example.com", "127.0.0.1");
        dns.put("metadata.example.com", "169.254.169.254");
        dns.put("cgnat.example.com", "100.64.1.1");
        dns.put("ula.example.com", "fd00::1");
        for (String url : List.of("http://www.patagonianwines.com.ar/", "ftp://www.patagonianwines.com.ar/",
                "https://user:secret@www.patagonianwines.com.ar/", "https://www.patagonianwines.com.ar:8443/",
                "https://localhost.example.com/", "https://metadata.example.com/latest",
                "https://cgnat.example.com/", "https://ula.example.com/", "https://unknown.example.com/",
                "https:///nohost", "not a url")) {
            assertThat(fetcher().fetch(url)).as(url).isEmpty();
        }
        assertThat(fetcher().fetch(null)).isEmpty();
        assertThat(requested).isEmpty();
    }

    @Test
    void refusesAHostThatResolvesToAnyPrivateAddress() {
        SafeCatalogSourcePageFetcher fetcher = new SafeCatalogSourcePageFetcher(host -> new InetAddress[]{
                InetAddress.getByName("93.184.216.34"), InetAddress.getByName("192.168.1.1")},
                (uri, timeout, limit) -> {
                    requested.add(uri);
                    return new Response(200, null, "text/html", new byte[0]);
                }, Duration.ofSeconds(5), 1024, 3);
        SafeCatalogSourcePageFetcher noAddress = new SafeCatalogSourcePageFetcher(host -> new InetAddress[0],
                (uri, timeout, limit) -> new Response(200, null, "text/html", new byte[0]), Duration.ofSeconds(5),
                1024, 3);

        assertThat(fetcher.fetch(PAGE)).isEmpty();
        assertThat(noAddress.fetch(PAGE)).isEmpty();
        assertThat(requested).isEmpty();
    }

    @Test
    void skipsNonTextPagesFailuresAndErrors() {
        responses.put(PAGE, new Response(200, null, "application/pdf", new byte[]{1}));
        assertThat(fetcher().fetch(PAGE)).isEmpty();
        responses.put(PAGE, new Response(200, null, null, new byte[]{1}));
        assertThat(fetcher().fetch(PAGE)).isEmpty();
        responses.put(PAGE, new Response(404, null, "text/html", new byte[0]));
        assertThat(fetcher().fetch(PAGE)).isEmpty();
        responses.put(PAGE, new Response(301, null, "text/html", new byte[0]));
        assertThat(fetcher().fetch(PAGE)).isEmpty();

        SafeCatalogSourcePageFetcher failing = new SafeCatalogSourcePageFetcher(this::resolve,
                (uri, timeout, limit) -> {
                    throw new IOException("too large");
                }, Duration.ofSeconds(5), 1024, 3);
        assertThat(failing.fetch(PAGE)).isEmpty();
        SafeCatalogSourcePageFetcher interrupted = new SafeCatalogSourcePageFetcher(this::resolve,
                (uri, timeout, limit) -> {
                    throw new InterruptedException();
                }, Duration.ofSeconds(5), 1024, 3);
        assertThat(interrupted.fetch(PAGE)).isEmpty();
        assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    void passesTheTimeAndSizeBoundsToTheRequestAndKeepsLongTitlesShort() {
        List<Object> bounds = new ArrayList<>();
        SafeCatalogSourcePageFetcher fetcher = new SafeCatalogSourcePageFetcher(this::resolve,
                (uri, timeout, limit) -> {
                    bounds.add(timeout);
                    bounds.add(limit);
                    return new Response(200, null, "text/html",
                            ("<title>" + "t".repeat(400) + "</title>").getBytes(StandardCharsets.UTF_8));
                }, Duration.ofSeconds(5), 1_572_864, 3);

        assertThat(fetcher.fetch(PAGE).orElseThrow().title()).hasSize(300);
        assertThat(bounds).containsExactly(Duration.ofSeconds(5), 1_572_864);
        assertThatThrownBy(() -> new SafeCatalogSourcePageFetcher(this::resolve, (uri, timeout, limit) -> null,
                Duration.ofSeconds(5), 0, 3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SafeCatalogSourcePageFetcher(this::resolve, (uri, timeout, limit) -> null,
                Duration.ofSeconds(5), 10, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void classifiesPublicAndReservedAddresses() throws UnknownHostException {
        for (String address : List.of("93.184.216.34", "200.58.112.10", "2606:4700::6810:84e5")) {
            assertThat(SafeCatalogSourcePageFetcher.isPublic(InetAddress.getByName(address))).as(address).isTrue();
        }
        for (String address : List.of("0.0.0.0", "0.1.2.3", "10.1.1.1", "100.127.255.255", "127.0.0.1", "169.254.1.1",
                "172.16.0.1", "192.0.0.8", "192.0.2.1", "192.168.0.1", "198.18.0.1", "198.51.100.1", "203.0.113.1",
                "224.0.0.1", "240.0.0.1", "255.255.255.255", "::", "::1", "fe80::1", "fc00::1", "fd12::1", "ff02::1",
                "64:ff9b::a00:1", "2001:db8::1", "::ffff:10.0.0.1", "::127.0.0.1", "::a9fe:a9fe", "2002:a9fe:a9fe::",
                "2002:7f00:1::1", "2001:0:4136:e378:8000:63bf:3fff:fdd2")) {
            assertThat(SafeCatalogSourcePageFetcher.isPublic(InetAddress.getByName(address))).as(address).isFalse();
        }
    }

    @Test
    void decodesEntitiesItCanAndBlanksOthers() {
        assertThat(SafeCatalogSourcePageFetcher.decode("Torront&eacute;s &uuml; &#xFFFFFF; &bogus; &lt;b&gt; &#36;"))
                .isEqualTo("Torrontes u" + " ".repeat(5) + "<b> $");
    }

    private SafeCatalogSourcePageFetcher fetcher() {
        return new SafeCatalogSourcePageFetcher(this::resolve, (uri, timeout, limit) -> {
            requested.add(uri);
            Response response = responses.get(uri.toString());
            if (response == null) {
                throw new IOException("no such page");
            }
            return response;
        }, Duration.ofSeconds(5), 1_572_864, 3);
    }

    private InetAddress[] resolve(String host) throws UnknownHostException {
        String address = dns.get(host);
        if (address == null) {
            throw new UnknownHostException(host);
        }
        return new InetAddress[]{InetAddress.getByName(address)};
    }

    private void html(String url, String type, String body) {
        responses.put(url, new Response(200, null, type, body.getBytes(StandardCharsets.UTF_8)));
    }
}
