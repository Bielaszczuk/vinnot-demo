package com.vinnot.ai.application.port.out;

import java.util.UUID;

/**
 * Hands a wine whose profile was just generated to the best-effort lookup of its missing catalog data (#563). It
 * returns at once: the profile never waits on, nor fails because of, that lookup.
 */
public interface WineCatalogSuggestionQueue {

    void enqueue(UUID wineId);
}
