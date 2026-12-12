package com.vinnot.wine.application.port.in;

import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;

/** Approves a catalog suggestion, applying its value to the wine, or rejects it (#563). */
public interface ReviewWineCatalogSuggestionUseCase {

    WineCatalogSuggestionResponse execute(ReviewWineCatalogSuggestionCommand command);
}
