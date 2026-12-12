package com.vinnot.wine.application.query.handler;

import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.port.in.ListPendingWineCatalogSuggestionsUseCase;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort.SuggestionView;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort;
import com.vinnot.wine.application.query.model.ListPendingWineCatalogSuggestionsQuery;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.CatalogMatch;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

/**
 * Lists pending catalog suggestions, oldest first, with the catalog entry each proposed region or country matches
 * today. The match is computed on read so it follows catalog changes made after the suggestion was stored.
 */
@Service
@RequiredArgsConstructor
public class ListPendingWineCatalogSuggestionsQueryHandler implements ListPendingWineCatalogSuggestionsUseCase {

    static final int MAX_PAGE_SIZE = 100;

    private final WineCatalogSuggestionQueryPort suggestionQuery;
    private final WineSubmissionCatalogLookupPort catalog;

    @Override
    @Transactional(readOnly = true)
    public PageResult<WineCatalogSuggestionResponse> execute(ListPendingWineCatalogSuggestionsQuery query) {
        return suggestionQuery.findPending(PageQuery.bounded(query.page(), query.size(), MAX_PAGE_SIZE))
                .map(view -> WineCatalogSuggestionResponses.from(view, catalogMatch(view).orElse(null)));
    }

    private Optional<CatalogMatch> catalogMatch(SuggestionView view) {
        return switch (view.field()) {
            case COUNTRY -> catalog.matchCountry(view.proposedValue())
                    .map(country -> new CatalogMatch(country.id(), country.name()));
            case REGION -> (Objects.nonNull(view.countryId())
                    ? catalog.matchRegion(view.countryId(), view.proposedValue())
                    : catalog.matchRegionInAnyCountry(view.proposedValue()))
                    .map(region -> new CatalogMatch(region.id(), region.name()));
            case GRAPES, ALTITUDE -> Optional.empty();
        };
    }
}
