package com.vinnot.wine.application.port.out;

import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read model of catalog suggestions with the wine and winery names reviewers need. */
public interface WineCatalogSuggestionQueryPort {

    /** Pending suggestions, oldest first. */
    PageResult<SuggestionView> findPending(PageQuery pageQuery);

    Optional<SuggestionView> findById(UUID id);

    /**
     * One suggestion with its wine. {@code countryId} is the wine's country, else its winery's: the country a proposed
     * region name is matched in. {@code composition} (GRAPES) and {@code altitude} (ALTITUDE) are null for other
     * fields; {@code sources} are the verified pages, empty only for rows stored before #568.
     */
    record SuggestionView(
            UUID id,
            UUID wineId,
            String wineName,
            String wineryName,
            UUID countryId,
            WineCatalogSuggestionField field,
            String proposedValue,
            GrapeComposition composition,
            VineyardAltitude altitude,
            List<WineCatalogSuggestionSource> sources,
            WineCatalogSuggestionConfidence confidence,
            WineCatalogSuggestionStatus status,
            Instant createdAt,
            Instant reviewedAt) {
    }
}
