package com.vinnot.wine.application.query.handler;

import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort.SuggestionView;
import com.vinnot.wine.application.query.response.GrapeShareResponse;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.CatalogMatch;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.ProposedAltitude;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.Source;
import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;

import java.util.List;
import java.util.Objects;

/** Maps the catalog suggestion read model to its response. */
public final class WineCatalogSuggestionResponses {

    private WineCatalogSuggestionResponses() {
    }

    public static WineCatalogSuggestionResponse from(SuggestionView view, CatalogMatch catalogMatch) {
        return new WineCatalogSuggestionResponse(view.id(), view.wineId(), view.wineName(), view.wineryName(),
                view.field(), view.proposedValue(), WineCatalogSuggestion.values(view.field(), view.proposedValue()),
                GrapeShareResponse.from(view.composition()),
                Objects.nonNull(view.altitude())
                        ? new ProposedAltitude(view.altitude().minMeters(), view.altitude().maxMeters()) : null,
                Objects.requireNonNullElse(view.sources(), List.<WineCatalogSuggestionSource>of()).stream().map(source -> new Source(source.url(), source.title())).toList(),
                view.confidence(), view.status(), catalogMatch, view.createdAt(), view.reviewedAt());
    }
}
