package com.vinnot.wine.application.command.handler;

import com.vinnot.wine.application.command.model.SuggestMissingWineCatalogDataCommand;
import com.vinnot.wine.application.port.out.CatalogSourcePagePort;
import com.vinnot.wine.application.port.out.CatalogSourcePagePort.SourcePage;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort.Proposal;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort.ProposedGrape;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionRepositoryPort;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort.CatalogEntry;
import com.vinnot.wine.application.port.out.WineryQueryPort;
import com.vinnot.wine.application.port.out.WineryQueryPort.WineryData;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.wine.domain.valueobject.WineType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SuggestMissingWineCatalogDataCommandHandlerTest {

    private static final UUID WINERY = UUID.randomUUID();
    private static final String WINERY_PAGE = "https://www.furfaro.com.ar/gran-reserva";
    private static final String SHOP_PAGE = "https://tienda.example.com/furfaro";

    private final WineRepositoryPort wines = mock(WineRepositoryPort.class);
    private final WineryQueryPort wineries = mock(WineryQueryPort.class);
    private final WineCatalogSuggestionRepositoryPort suggestions = mock(WineCatalogSuggestionRepositoryPort.class);
    private final WineCatalogSuggestionProviderPort provider = mock(WineCatalogSuggestionProviderPort.class);
    private final WineSubmissionCatalogLookupPort catalog = mock(WineSubmissionCatalogLookupPort.class);
    private final CatalogSourcePagePort pages = mock(CatalogSourcePagePort.class);
    private SuggestMissingWineCatalogDataCommandHandler handler;

    @BeforeEach
    void setUp() {
        handler = new SuggestMissingWineCatalogDataCommandHandler(wines, wineries, suggestions, provider, catalog,
                pages);
        when(suggestions.findPendingOrRejectedFields(any())).thenReturn(Set.of());
        when(suggestions.savePendingIfAbsent(any())).thenReturn(true);
        when(catalog.matchGrape(anyString())).thenReturn(Optional.empty());
        when(catalog.matchCountry(anyString())).thenReturn(Optional.empty());
        when(pages.fetch(anyString())).thenReturn(Optional.empty());
        when(wineries.findById(WINERY)).thenReturn(Optional.of(winery(null, null)));
    }

    /** #568 S1/S3/S4: every value is kept with the pages that name the wine and state it. */
    @Test
    void storesVerifiedSuggestionsForEveryMissingFieldInCatalogSpellingWithTheirSources() {
        Wine wine = sparseWine();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(catalog.matchGrape("malbec")).thenReturn(Optional.of("Malbec"));
        when(catalog.matchCountry("AR")).thenReturn(Optional.of(new CatalogEntry(UUID.randomUUID(), "Argentina")));
        page(WINERY_PAGE, "Gran Reserva", "Famiglia Furfaro Gran Reserva: 60% Malbec y 40% Cabernet Sauvignon. "
                + "Mendoza, Argentina. Viñedos entre 900 y 1.100 msnm.");
        page(SHOP_PAGE, null, "Gran Reserva de Famiglia Furfaro, un corte de Malbec y Cabernet Sauvignon.");
        List<String> sources = List.of(WINERY_PAGE, SHOP_PAGE);
        when(provider.propose(any())).thenReturn(Optional.of(List.of(
                grapes(sources, new ProposedGrape("malbec", 60), new ProposedGrape("Cabernet Sauvignon", 40)),
                name(WineCatalogSuggestionField.REGION, "Mendoza", sources),
                name(WineCatalogSuggestionField.COUNTRY, "AR", sources),
                new Proposal(WineCatalogSuggestionField.ALTITUDE, null, null, 900, 1100, sources, false))));

        int stored = handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()));

        assertThat(stored).isEqualTo(4);
        var request = ArgumentCaptor.forClass(WineCatalogSuggestionProviderPort.Request.class);
        verify(provider).propose(request.capture());
        assertThat(request.getValue().missing()).containsExactlyInAnyOrder(WineCatalogSuggestionField.values());
        assertThat(request.getValue().wineName()).isEqualTo("Gran Reserva");
        assertThat(request.getValue().wineryName()).isEqualTo("Famiglia Furfaro");
        assertThat(request.getValue().imageUrl()).isEqualTo("https://images.vinnot.com/labels/gran-reserva.jpg");
        List<WineCatalogSuggestion> saved = saved(4);
        WineCatalogSuggestion grapes = saved.get(0);
        assertThat(grapes.getComposition().shares()).containsExactly(new Share("Malbec", 60),
                new Share("Cabernet Sauvignon", 40));
        assertThat(grapes.getProposedValue()).isEqualTo("Malbec, Cabernet Sauvignon");
        assertThat(grapes.getSources()).containsExactly(new WineCatalogSuggestionSource(WINERY_PAGE, "Gran Reserva"),
                new WineCatalogSuggestionSource(SHOP_PAGE, null));
        assertThat(grapes.getConfidence()).isEqualTo(WineCatalogSuggestionConfidence.HIGH);
        assertThat(saved.get(1).getProposedValue()).isEqualTo("Mendoza");
        assertThat(saved.get(1).getSources()).extracting(WineCatalogSuggestionSource::url).containsExactly(WINERY_PAGE);
        assertThat(saved.get(1).getConfidence()).isEqualTo(WineCatalogSuggestionConfidence.MEDIUM);
        assertThat(saved.get(2).getProposedValue()).isEqualTo("Argentina");
        assertThat(saved.get(3).getAltitude()).isEqualTo(VineyardAltitude.of(900, 1100));
        verify(pages, times(1)).fetch(WINERY_PAGE);
        verify(pages, times(1)).fetch(SHOP_PAGE);
        verify(wines, never()).save(any());
    }

    @Test
    void neverAsksForAFieldTheWineOrItsWineryAlreadyHas() {
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Malbec").wineryId(WINERY).wineType(WineType.RED)
                .grapes(List.of("Malbec")).vineyardAltitude(VineyardAltitude.of(1000, 1000)).build();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(wineries.findById(WINERY)).thenReturn(Optional.of(winery("Mendoza", "Argentina")));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isZero();

        verifyNoInteractions(provider, pages);
        verify(suggestions, never()).savePendingIfAbsent(any());
    }

    @Test
    void asksForTheGrapesOfAWineWhoseGrapesOnlySayBlendAndSendsOnlyItsRealGrapes() {
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Blend de Familia").wineryId(WINERY)
                .wineType(WineType.RED).grapes(List.of("Malbec", "Blend"))
                .vineyardAltitude(VineyardAltitude.of(1000, 1000)).build();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(wineries.findById(WINERY)).thenReturn(Optional.of(winery("Mendoza", "Argentina")));
        when(provider.propose(any())).thenReturn(Optional.of(List.of()));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isZero();

        var request = ArgumentCaptor.forClass(WineCatalogSuggestionProviderPort.Request.class);
        verify(provider).propose(request.capture());
        assertThat(request.getValue().missing()).containsExactly(WineCatalogSuggestionField.GRAPES);
        assertThat(request.getValue().grapes()).containsExactly("Malbec");
    }

    @Test
    void skipsFieldsWithAPendingOrRejectedSuggestionAndIgnoresProposalsForOtherFields() {
        Wine wine = sparseWine();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(suggestions.findPendingOrRejectedFields(wine.getId())).thenReturn(Set.of(WineCatalogSuggestionField.GRAPES,
                WineCatalogSuggestionField.COUNTRY, WineCatalogSuggestionField.ALTITUDE));
        page(WINERY_PAGE, null, "Gran Reserva, Mendoza, 100% Malbec");
        when(provider.propose(any())).thenReturn(Optional.of(Arrays.asList(null,
                grapes(List.of(WINERY_PAGE), new ProposedGrape("Malbec", null)),
                name(WineCatalogSuggestionField.REGION, "Mendoza", List.of(WINERY_PAGE)))));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isEqualTo(1);

        var request = ArgumentCaptor.forClass(WineCatalogSuggestionProviderPort.Request.class);
        verify(provider).propose(request.capture());
        assertThat(request.getValue().missing()).containsExactly(WineCatalogSuggestionField.REGION);
        assertThat(saved(1).getFirst().getField()).isEqualTo(WineCatalogSuggestionField.REGION);
    }

    /** #568 S1: a value is stored only when a fetched page names the wine and states the value. */
    @Test
    void storesNothingWithoutAFetchedPageThatNamesTheWineAndStatesTheValue() {
        Wine wine = sparseWine();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        page("https://other.example.com/a", null, "Catena Zapata Malbec from Mendoza at 1100 m");
        page("https://other.example.com/b", null, "Gran Reserva of Famiglia Furfaro, a great wine");
        List<String> sources = Arrays.asList(null, " ", "https://other.example.com/a", "https://other.example.com/b",
                "https://unreachable.example.com/c");
        when(provider.propose(any())).thenReturn(Optional.of(List.of(
                grapes(sources, new ProposedGrape("Malbec", null)),
                name(WineCatalogSuggestionField.REGION, "Mendoza", sources),
                new Proposal(WineCatalogSuggestionField.COUNTRY, null, List.of(), null, null, sources, false),
                new Proposal(WineCatalogSuggestionField.ALTITUDE, List.of(), List.of(), 1100, 1100, null, false))));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isZero();

        verify(suggestions, never()).savePendingIfAbsent(any());
        verify(pages, times(1)).fetch("https://unreachable.example.com/c");
    }

    /** #568 S2: shares are kept only when a verified page states them. */
    @Test
    void dropsTheSharesNoVerifiedPageStates() {
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Gran Reserva").wineryId(WINERY).wineType(WineType.RED)
                .regionName("Mendoza").countryName("Argentina").vineyardAltitude(VineyardAltitude.of(900, 900))
                .build();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        page(SHOP_PAGE, "Shop", "Famiglia Furfaro blend of Merlot and Pinot Noir");
        when(provider.propose(any())).thenReturn(Optional.of(List.of(grapes(List.of(SHOP_PAGE),
                new ProposedGrape("Merlot", 70), null, new ProposedGrape(" ", 10), new ProposedGrape(null, 5),
                new ProposedGrape("Pinot Noir", 30)))));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isEqualTo(1);

        assertThat(saved(1).getFirst().getComposition().shares()).containsExactly(new Share("Merlot", null),
                new Share("Pinot Noir", null));
    }

    /** #568 S2: Piedra Parada Red Blend never gets "Pinot Noir" alone; an impossible altitude is discarded too. */
    @Test
    void discardsASingleGrapeForABlendAndAnImpossibleAltitude() {
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Piedra Parada Red Blend").wineryId(WINERY)
                .wineType(WineType.RED).regionName("Chubut").countryName("Argentina").build();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        page(WINERY_PAGE, null, "Piedra Parada Red Blend: Pinot Noir from 300 m to 1700 m");
        when(provider.propose(any())).thenReturn(Optional.of(List.of(
                grapes(List.of(WINERY_PAGE), new ProposedGrape("Pinot Noir", null)),
                new Proposal(WineCatalogSuggestionField.ALTITUDE, null, null, 1700, 300, List.of(WINERY_PAGE),
                        false))));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isZero();

        verify(suggestions, never()).savePendingIfAbsent(any());
    }

    @Test
    void countsOnlyNewRows() {
        Wine wine = sparseWine();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(suggestions.savePendingIfAbsent(any())).thenReturn(false);
        page(WINERY_PAGE, null, "Famiglia Furfaro, Mendoza");
        when(provider.propose(any())).thenReturn(Optional.of(List.of(
                name(WineCatalogSuggestionField.REGION, "Mendoza", List.of(WINERY_PAGE)))));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isZero();

        verify(suggestions).savePendingIfAbsent(any());
    }

    @Test
    void fetchesEachCitedPageOnceAndAtMostTheLookupBound() {
        Wine wine = sparseWine();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        List<String> first = IntStream.range(0, 8).mapToObj(SuggestMissingWineCatalogDataCommandHandlerTest::site)
                .toList();
        List<String> second = IntStream.range(4, 14).mapToObj(SuggestMissingWineCatalogDataCommandHandlerTest::site)
                .toList();
        List<String> third = IntStream.range(10, 16).mapToObj(SuggestMissingWineCatalogDataCommandHandlerTest::site)
                .toList();
        when(provider.propose(any())).thenReturn(Optional.of(List.of(
                name(WineCatalogSuggestionField.REGION, "Mendoza", first),
                name(WineCatalogSuggestionField.COUNTRY, "Argentina", second),
                new Proposal(WineCatalogSuggestionField.ALTITUDE, null, null, 900, 900, third, false))));

        handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()));

        verify(pages, times(SuggestMissingWineCatalogDataCommandHandler.MAX_PAGES_PER_LOOKUP)).fetch(anyString());
        verify(pages, times(1)).fetch(site(4));
        verify(pages, never()).fetch(site(6 + SuggestMissingWineCatalogDataCommandHandler.MAX_SOURCES_PER_VALUE));
        verify(pages, never()).fetch(site(15));
    }

    @Test
    void anUnknownWineAsksNothing() {
        UUID missing = UUID.randomUUID();
        when(wines.findById(missing)).thenReturn(Optional.empty());

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(missing))).isZero();

        verifyNoInteractions(provider);
    }

    /** #563 follow-up: a field the lookup produced no verified value for is not paid for again soon. */
    @Test
    void doesNotAskAgainForAFieldTheLookupRecentlyFoundNoVerifiedValueFor() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-17T12:00:00Z"));
        handler = new SuggestMissingWineCatalogDataCommandHandler(wines, wineries, suggestions, provider, catalog,
                pages, clock);
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Gran Reserva").wineryId(WINERY).wineType(WineType.RED)
                .vineyardAltitude(VineyardAltitude.of(900, 900)).build();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(wineries.findById(WINERY)).thenReturn(Optional.of(winery("Mendoza", "Argentina")));
        when(provider.propose(any())).thenReturn(Optional.of(List.of(
                grapes(List.of(WINERY_PAGE), new ProposedGrape("Malbec", null)))));

        handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()));
        clock.advance(SuggestMissingWineCatalogDataCommandHandler.UNANSWERED_RETRY_AFTER.minusMinutes(1));
        handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()));
        verify(provider, times(1)).propose(any());

        clock.advance(Duration.ofMinutes(2));
        handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()));
        verify(provider, times(2)).propose(any());
    }

    @Test
    void asksAgainAfterALookupThatGotNoAnswerAtAll() {
        Wine wine = sparseWine();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(provider.propose(any())).thenReturn(Optional.empty());

        handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()));
        handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()));

        verify(provider, times(2)).propose(any());
        verify(suggestions, never()).savePendingIfAbsent(any());
    }

    @Test
    void sendsTheWinesOwnOriginAndAsksOnlyForItsGrapesAndAltitudeWithoutAWinery() {
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Reserva").wineType(WineType.RED).vintage(2020)
                .regionName(" Valle de Uco ").countryName("Argentina").build();
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        when(provider.propose(any())).thenReturn(Optional.of(List.of()));

        assertThat(handler.execute(new SuggestMissingWineCatalogDataCommand(wine.getId()))).isZero();

        var request = ArgumentCaptor.forClass(WineCatalogSuggestionProviderPort.Request.class);
        verify(provider).propose(request.capture());
        assertThat(request.getValue().missing()).containsExactlyInAnyOrder(WineCatalogSuggestionField.GRAPES,
                WineCatalogSuggestionField.ALTITUDE);
        assertThat(request.getValue().region()).isEqualTo("Valle de Uco");
        assertThat(request.getValue().country()).isEqualTo("Argentina");
        assertThat(request.getValue().wineryName()).isNull();
        assertThat(request.getValue().wineType()).isEqualTo("red");
        assertThat(request.getValue().vintage()).isEqualTo(2020);
        assertThat(request.getValue().imageUrl()).isNull();
        verify(wineries, never()).findById(any());
    }

    private void page(String url, String title, String text) {
        when(pages.fetch(url)).thenReturn(Optional.of(new SourcePage(url, title, text)));
    }

    private List<WineCatalogSuggestion> saved(int count) {
        var saved = ArgumentCaptor.forClass(WineCatalogSuggestion.class);
        verify(suggestions, times(count)).savePendingIfAbsent(saved.capture());
        return saved.getAllValues();
    }

    private static String site(int index) {
        return "https://site" + index + ".example.com/";
    }

    private static Proposal grapes(List<String> sources, ProposedGrape... grapes) {
        return new Proposal(WineCatalogSuggestionField.GRAPES, List.of(), Arrays.asList(grapes), null, null, sources,
                false);
    }

    private static Proposal name(WineCatalogSuggestionField field, String value, List<String> sources) {
        return new Proposal(field, Arrays.asList(null, value), List.of(), null, null, sources, false);
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static Wine sparseWine() {
        return Wine.builder().id(UUID.randomUUID()).name("Gran Reserva").wineryId(WINERY).wineType(WineType.RED)
                .imageUrl("https://images.vinnot.com/labels/gran-reserva.jpg").build();
    }

    private static WineryData winery(String region, String country) {
        return new WineryData(WINERY, "Famiglia Furfaro", country, region, null, null, null, null, null, null,
                null, null, null, null);
    }
}
