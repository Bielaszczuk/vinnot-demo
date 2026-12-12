package com.vinnot.wine.application.query.handler;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort.SuggestionView;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort.CatalogEntry;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort.RegionEntry;
import com.vinnot.wine.application.query.model.ListPendingWineCatalogSuggestionsQuery;
import com.vinnot.wine.application.query.response.GrapeShareResponse;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.CatalogMatch;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.ProposedAltitude;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.Source;
import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ListPendingWineCatalogSuggestionsQueryHandlerTest {

    private final WineCatalogSuggestionQueryPort query = mock(WineCatalogSuggestionQueryPort.class);
    private final WineSubmissionCatalogLookupPort catalog = mock(WineSubmissionCatalogLookupPort.class);
    private final ListPendingWineCatalogSuggestionsQueryHandler handler =
            new ListPendingWineCatalogSuggestionsQueryHandler(query, catalog);

    @Test
    void listsPendingSuggestionsWithTheCatalogEntryEachRegionOrCountryMatches() {
        UUID argentina = UUID.randomUUID();
        UUID mendoza = UUID.randomUUID();
        SuggestionView grapes = view(WineCatalogSuggestionField.GRAPES, "Malbec, Bonarda", null);
        SuggestionView region = view(WineCatalogSuggestionField.REGION, "Mendoza", argentina);
        SuggestionView unknownRegion = view(WineCatalogSuggestionField.REGION, "Valle Inventado", null);
        SuggestionView country = view(WineCatalogSuggestionField.COUNTRY, "Argentina", null);
        when(query.findPending(PageQuery.of(1, 4)))
                .thenReturn(PageResult.of(List.of(grapes, region, unknownRegion, country), 1, 4, 9));
        when(catalog.matchRegion(argentina, "Mendoza")).thenReturn(Optional.of(new RegionEntry(mendoza, "Mendoza", argentina)));
        when(catalog.matchRegionInAnyCountry(anyString())).thenReturn(Optional.empty());
        when(catalog.matchCountry("Argentina")).thenReturn(Optional.of(new CatalogEntry(argentina, "Argentina")));

        var page = handler.execute(new ListPendingWineCatalogSuggestionsQuery(1, 4));

        assertThat(page.totalElements()).isEqualTo(9);
        assertThat(page.content()).extracting(response -> response.catalogMatch()).containsExactly(
                null, new CatalogMatch(mendoza, "Mendoza"), null, new CatalogMatch(argentina, "Argentina"));
        assertThat(page.content().getFirst().proposedValues()).containsExactly("Malbec", "Bonarda");
        assertThat(page.content().getFirst().wineName()).isEqualTo("Gran Reserva");
        assertThat(page.content().getFirst().wineryName()).isEqualTo("Famiglia Furfaro");
    }

    /** #568: reviewers see each grape's share, the proposed altitude and the verified pages. */
    @Test
    void showsTheSharesTheAltitudeAndTheVerifiedSourcesOfEachSuggestion() {
        WineCatalogSuggestionSource source = new WineCatalogSuggestionSource("https://www.bodega.com.ar/x", "Red Blend");
        SuggestionView grapes = new SuggestionView(UUID.randomUUID(), UUID.randomUUID(), "Piedra Parada Red Blend",
                "Patagonian Wines", null, WineCatalogSuggestionField.GRAPES, "Merlot, Pinot Noir",
                GrapeComposition.of(List.of(new Share("Merlot", 70), new Share("Pinot Noir", 30))), null,
                List.of(source), WineCatalogSuggestionConfidence.MEDIUM, WineCatalogSuggestionStatus.PENDING,
                Instant.now(), null);
        SuggestionView altitude = new SuggestionView(UUID.randomUUID(), UUID.randomUUID(), "Piedra Parada Red Blend",
                "Patagonian Wines", null, WineCatalogSuggestionField.ALTITUDE, "300-400 m", null,
                VineyardAltitude.of(300, 400), null, WineCatalogSuggestionConfidence.MEDIUM,
                WineCatalogSuggestionStatus.PENDING, Instant.now(), null);
        when(query.findPending(PageQuery.of(0, 20))).thenReturn(PageResult.of(List.of(grapes, altitude), 0, 20, 2));

        List<WineCatalogSuggestionResponse> content = handler.execute(new ListPendingWineCatalogSuggestionsQuery(0, 20))
                .content();

        assertThat(content.get(0).proposedComposition()).containsExactly(new GrapeShareResponse("Merlot", 70),
                new GrapeShareResponse("Pinot Noir", 30));
        assertThat(content.get(0).proposedAltitude()).isNull();
        assertThat(content.get(0).sources()).containsExactly(new Source("https://www.bodega.com.ar/x", "Red Blend"));
        assertThat(content.get(0).catalogMatch()).isNull();
        assertThat(content.get(1).proposedAltitude()).isEqualTo(new ProposedAltitude(300, 400));
        assertThat(content.get(1).proposedComposition()).isNull();
        assertThat(content.get(1).proposedValues()).containsExactly("300-400 m");
        assertThat(content.get(1).sources()).isEmpty();
        assertThat(content.get(1).catalogMatch()).isNull();
    }

    @Test
    void refusesOversizedPages() {
        assertThatThrownBy(() -> handler.execute(new ListPendingWineCatalogSuggestionsQuery(0, 101)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    private static SuggestionView view(WineCatalogSuggestionField field, String value, UUID countryId) {
        return new SuggestionView(UUID.randomUUID(), UUID.randomUUID(), "Gran Reserva", "Famiglia Furfaro", countryId,
                field, value, null, null, List.of(), WineCatalogSuggestionConfidence.HIGH,
                WineCatalogSuggestionStatus.PENDING, Instant.now(), null);
    }
}
