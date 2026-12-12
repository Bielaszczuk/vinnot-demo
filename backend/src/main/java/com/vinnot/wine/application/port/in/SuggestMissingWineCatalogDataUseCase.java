package com.vinnot.wine.application.port.in;

import com.vinnot.wine.application.command.model.SuggestMissingWineCatalogDataCommand;

/**
 * Asks the AI for a wine's missing grapes, region or country and stores the answers as pending catalog suggestions
 * (#563). It never changes the wine: an admin or moderator reviews every suggestion.
 */
public interface SuggestMissingWineCatalogDataUseCase {

    /** @return how many new pending suggestions were stored */
    int execute(SuggestMissingWineCatalogDataCommand command);
}
