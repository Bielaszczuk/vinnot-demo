package com.vinnot.wine.application.command.model;

import java.util.Objects;
import java.util.UUID;

/** Look up the missing catalog data of one wine. */
public record SuggestMissingWineCatalogDataCommand(UUID wineId) {

    public SuggestMissingWineCatalogDataCommand {
        Objects.requireNonNull(wineId, "Wine ID cannot be null");
    }
}
