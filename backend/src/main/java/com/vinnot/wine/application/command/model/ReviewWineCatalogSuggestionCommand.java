package com.vinnot.wine.application.command.model;

import java.util.Objects;
import java.util.UUID;

/**
 * A reviewer's decision on a catalog suggestion. {@code catalogId} picks the catalog region or country to apply when
 * the proposed name matches no single catalog entry, or overrides the match; it is ignored on a rejection.
 */
public record ReviewWineCatalogSuggestionCommand(UUID suggestionId, UUID reviewerId, Decision decision, UUID catalogId) {

    public enum Decision { APPROVE, REJECT }

    public ReviewWineCatalogSuggestionCommand {
        Objects.requireNonNull(suggestionId, "Suggestion ID cannot be null");
        Objects.requireNonNull(reviewerId, "Reviewer ID cannot be null");
        Objects.requireNonNull(decision, "Decision cannot be null");
    }
}
