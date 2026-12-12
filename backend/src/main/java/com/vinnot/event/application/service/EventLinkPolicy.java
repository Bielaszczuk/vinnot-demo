package com.vinnot.event.application.service;

import com.vinnot.shared.domain.exception.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Which links an organizer may save on an event. The website and the payment QR link must be https; the
 * image is either a managed cover upload ({@code /api/uploads/covers/...}) or an https URL on an allowed
 * host: the storage public host plus the hosts listed in {@code app.events.image-hosts}. A value equal
 * to the one already stored is accepted as is, so events saved before these rules keep their links.
 */
@Service
public class EventLinkPolicy {

    public static final String URL_NOT_HTTPS = "EVENT_URL_NOT_HTTPS";
    public static final String IMAGE_HOST_NOT_ALLOWED = "EVENT_IMAGE_HOST_NOT_ALLOWED";
    private static final String MANAGED_COVER_PREFIX = "/api/uploads/covers/";

    private final Set<String> imageHosts;

    public EventLinkPolicy(
            @Value("${app.storage.r2.public-base-url:}") String storagePublicBaseUrl,
            @Value("${app.events.image-hosts:}") String extraImageHosts) {
        this.imageHosts = Stream.concat(
                        Stream.ofNullable(hostOf(storagePublicBaseUrl)),
                        Arrays.stream(Objects.requireNonNullElse(extraImageHosts, "").split(",")))
                .map(String::trim)
                .filter(host -> !host.isEmpty())
                .map(host -> host.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Returns {@code url} when it may be saved in {@code field}, otherwise fails with {@link #URL_NOT_HTTPS}. */
    public String requireHttps(String field, String url, String stored) {
        if (unchecked(url, stored) || Objects.nonNull(httpsHost(url))) {
            return url;
        }
        throw new DomainException(URL_NOT_HTTPS, "The event " + field + " must be an https URL");
    }

    /** Returns {@code url} when it may be saved as the event image, otherwise fails with a policy code. */
    public String requireAllowedImage(String url, String stored) {
        if (unchecked(url, stored) || url.startsWith(MANAGED_COVER_PREFIX)) {
            return url;
        }
        String host = httpsHost(url);
        if (Objects.isNull(host)) {
            throw new DomainException(URL_NOT_HTTPS, "The event imageUrl must be an https URL");
        }
        if (!imageHosts.contains(host)) {
            throw new DomainException(IMAGE_HOST_NOT_ALLOWED, "The event image host is not allowed: " + host);
        }
        return url;
    }

    private static boolean unchecked(String url, String stored) {
        return Objects.isNull(url) || url.isBlank() || url.equals(stored);
    }

    private static String httpsHost(String url) {
        try {
            URI uri = new URI(url.trim());
            String host = uri.getHost();
            boolean https = "https".equalsIgnoreCase(uri.getScheme());
            return https && Objects.nonNull(host) && Objects.isNull(uri.getUserInfo())
                    ? host.toLowerCase(Locale.ROOT) : null;
        } catch (URISyntaxException invalid) {
            return null;
        }
    }

    private static String hostOf(String baseUrl) {
        if (Objects.isNull(baseUrl) || baseUrl.isBlank()) {
            return null;
        }
        try {
            return new URI(baseUrl.trim()).getHost();
        } catch (URISyntaxException invalid) {
            return null;
        }
    }
}
