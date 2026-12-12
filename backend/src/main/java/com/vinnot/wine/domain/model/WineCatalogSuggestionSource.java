package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.DomainException;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * A web page that states a suggested catalog value (#568): Vinnot fetched it and found the wine and the value in its
 * text. Only https addresses are kept; the title is the page's own, shortened, or null when it has none.
 */
public record WineCatalogSuggestionSource(String url, String title) {

    public static final String INVALID = "INVALID_CATALOG_SUGGESTION_SOURCE";
    public static final int MAX_URL_LENGTH = 2000;
    public static final int MAX_TITLE_LENGTH = 300;
    /** Second-level labels under which a country code domain registers names, as in example.com.ar. */
    private static final int SECOND_LEVEL_DOMAIN_LABELS = 3;
    private static final Set<String> SECOND_LEVEL_LABELS = Set.of("com", "co", "net", "org", "gov", "gob", "edu", "ac");

    public WineCatalogSuggestionSource {
        String address = Objects.isNull(url) ? "" : url.strip();
        if (address.length() > MAX_URL_LENGTH || !address.toLowerCase(Locale.ROOT).startsWith("https://")
                || host(address).isEmpty()) {
            throw new DomainException(INVALID, "A catalog suggestion source is an https address");
        }
        url = address;
        String text = Objects.isNull(title) ? "" : title.strip().replaceAll("\\s+", " ");
        title = text.isEmpty() ? null : text.substring(0, Math.min(text.length(), MAX_TITLE_LENGTH));
    }

    /**
     * The name the site registered, such as patagonianwines.com.ar for www.patagonianwines.com.ar: two sources on the
     * same registrable domain count as one site.
     */
    public String registrableDomain() {
        String[] labels = host(url).split("\\.");
        boolean countryCodeSecondLevel = labels.length > 2 && labels[labels.length - 1].length() == 2
                && SECOND_LEVEL_LABELS.contains(labels[labels.length - 2]);
        int keep = countryCodeSecondLevel ? SECOND_LEVEL_DOMAIN_LABELS : 2;
        int start = Math.max(0, labels.length - keep);
        return String.join(".", Arrays.copyOfRange(labels, start, labels.length));
    }

    private static String host(String address) {
        try {
            String host = new URI(address).getHost();
            return Objects.isNull(host) ? "" : host.toLowerCase(Locale.ROOT);
        } catch (URISyntaxException invalid) {
            return "";
        }
    }
}
