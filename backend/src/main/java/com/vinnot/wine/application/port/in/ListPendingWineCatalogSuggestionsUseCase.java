package com.vinnot.wine.application.port.in;

import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.query.model.ListPendingWineCatalogSuggestionsQuery;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;

/** The pending AI catalog suggestions awaiting review, oldest first (#563). */
public interface ListPendingWineCatalogSuggestionsUseCase {

    PageResult<WineCatalogSuggestionResponse> execute(ListPendingWineCatalogSuggestionsQuery query);
}
