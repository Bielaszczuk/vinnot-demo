package com.vinnot.wine.application.port.out;

import java.util.Optional;

/**
 * Reads a public web page a researcher cited for a catalog suggestion (#568), so Vinnot checks what the page says
 * itself. Implementations guard the outbound request (https only, public addresses, bounded time and size) and never
 * throw: a page that cannot be read safely is empty.
 */
public interface CatalogSourcePagePort {

    Optional<SourcePage> fetch(String url);

    /** The page as read: the address it was found at, its title (null when none) and its plain text. */
    record SourcePage(String url, String title, String text) {
    }
}
