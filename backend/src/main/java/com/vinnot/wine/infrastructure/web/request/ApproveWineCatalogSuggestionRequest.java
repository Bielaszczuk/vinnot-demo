package com.vinnot.wine.infrastructure.web.request;

import java.util.UUID;

/**
 * Optional body of a catalog suggestion approval: {@code catalogId} is the catalog region or country to apply when the
 * proposed name matches no single catalog entry, or to apply instead of the match.
 */
public record ApproveWineCatalogSuggestionRequest(UUID catalogId) {
}
