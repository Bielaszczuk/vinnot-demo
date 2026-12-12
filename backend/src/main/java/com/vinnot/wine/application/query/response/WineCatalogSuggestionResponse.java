package com.vinnot.wine.application.query.response;

import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A catalog suggestion as reviewers see it. {@code catalogMatch} is the single catalog region or country the proposed
 * name matches today (REGION and COUNTRY only); when it is null the suggestion can only be approved with an explicit
 * catalog choice, or rejected. {@code proposedComposition} lists each proposed grape with its share (GRAPES),
 * {@code proposedAltitude} the proposed vineyard altitude range (ALTITUDE), and {@code sources} the web pages Vinnot
 * fetched and found to state the value (#568).
 */
public record WineCatalogSuggestionResponse(
        UUID id,
        UUID wineId,
        String wineName,
        String wineryName,
        WineCatalogSuggestionField field,
        String proposedValue,
        List<String> proposedValues,
        List<GrapeShareResponse> proposedComposition,
        ProposedAltitude proposedAltitude,
        List<Source> sources,
        WineCatalogSuggestionConfidence confidence,
        WineCatalogSuggestionStatus status,
        CatalogMatch catalogMatch,
        Instant createdAt,
        Instant reviewedAt) {

    /** A catalog entry a proposed region or country resolves to. */
    public record CatalogMatch(UUID id, String name) {
    }

    /** A proposed vineyard altitude range in meters; a single altitude has equal ends. */
    public record ProposedAltitude(int minMeters, int maxMeters) {
    }

    /** A verified web page: its address and title, or a null title when the page has none. */
    public record Source(String url, String title) {
    }
}
