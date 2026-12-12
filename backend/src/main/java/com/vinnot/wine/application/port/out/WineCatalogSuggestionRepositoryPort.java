package com.vinnot.wine.application.port.out;

import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Stores AI catalog suggestions; at most one pending suggestion exists per wine and field. */
public interface WineCatalogSuggestionRepositoryPort {

    /** Stores a new pending suggestion unless one is already pending for its wine and field. */
    boolean savePendingIfAbsent(WineCatalogSuggestion suggestion);

    /** Saves a reviewed suggestion. */
    WineCatalogSuggestion save(WineCatalogSuggestion suggestion);

    /** Loads a suggestion and locks it until the transaction ends. */
    Optional<WineCatalogSuggestion> findByIdForUpdate(UUID id);

    /**
     * The fields of a wine that are not asked again: those with a pending suggestion, and those whose suggestion a
     * reviewer rejected.
     */
    Set<WineCatalogSuggestionField> findPendingOrRejectedFields(UUID wineId);
}
