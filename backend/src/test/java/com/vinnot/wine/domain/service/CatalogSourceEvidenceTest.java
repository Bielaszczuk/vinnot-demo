package com.vinnot.wine.domain.service;

import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogSourceEvidenceTest {

    private static final CatalogSourceEvidence WINERY_PAGE = CatalogSourceEvidence.of("""
            PIEDRA PARADA — Red Blend 70% Merlot y 30 % Pinot Noir. Bodega Patagonian Wines, El Hoyo, Chubut.
            Viñedos entre 900 y 1.700 metros sobre el nivel del mar; la finca alta llega a 2,300 msnm.
            """);

    @Test
    void mentionsTheWineByItsNameOrItsWineryWithoutCaseOrAccents() {
        assertThat(WINERY_PAGE.mentionsWine("Piedra Parada", null)).isTrue();
        assertThat(WINERY_PAGE.mentionsWine("Gran Reserva", "Patagonian Wines")).isTrue();
        assertThat(WINERY_PAGE.mentionsWine("Gran Reserva", "Catena")).isFalse();
        assertThat(WINERY_PAGE.mentionsWine("Piedra", null)).isTrue();
        assertThat(WINERY_PAGE.mentionsWine("Parad", null)).isFalse();
        assertThat(WINERY_PAGE.mentionsWine(null, " ")).isFalse();
    }

    @Test
    void mentionsEveryGrapeAsWholeWords() {
        assertThat(WINERY_PAGE.mentionsAll(List.of("Merlot", "Pinot Nóir"))).isTrue();
        assertThat(WINERY_PAGE.mentionsAll(List.of("Merlot", "Malbec"))).isFalse();
        assertThat(WINERY_PAGE.mentionsAll(List.of())).isFalse();
        assertThat(WINERY_PAGE.mentions("Chubut")).isTrue();
    }

    @Test
    void statesTheSharesOnlyWhenEveryKnownPercentageAppears() {
        assertThat(WINERY_PAGE.statesShares(GrapeComposition.of(List.of(new Share("Merlot", 70),
                new Share("Pinot Noir", 30))))).isTrue();
        assertThat(WINERY_PAGE.statesShares(GrapeComposition.of(List.of(new Share("Merlot", 60),
                new Share("Pinot Noir", 40))))).isFalse();
        assertThat(WINERY_PAGE.statesShares(GrapeComposition.ofNames(List.of("Merlot")))).isFalse();
        assertThat(CatalogSourceEvidence.of("100% Malbec").statesShares(GrapeComposition.of(List.of(
                new Share("Malbec", 100))))).isTrue();
        assertThat(CatalogSourceEvidence.of("1100% Malbec").statesShares(GrapeComposition.of(List.of(
                new Share("Malbec", 100))))).isFalse();
        assertThat(CatalogSourceEvidence.of("85 por ciento Malbec, 15 percent Syrah").statesShares(
                GrapeComposition.of(List.of(new Share("Malbec", 85), new Share("Syrah", 15))))).isTrue();
    }

    @Test
    void statesAnAltitudeWhenEachNumberAppearsWithAUnit() {
        assertThat(WINERY_PAGE.statesAltitude(VineyardAltitude.of(900, 1700))).isTrue();
        assertThat(WINERY_PAGE.statesAltitude(VineyardAltitude.of(2300, 2300))).isTrue();
        assertThat(WINERY_PAGE.statesAltitude(VineyardAltitude.of(900, 1800))).isFalse();
        assertThat(CatalogSourceEvidence.of("Elevation: 1200m. Founded 1998.")
                .statesAltitude(VineyardAltitude.of(1200, 1200))).isTrue();
        assertThat(CatalogSourceEvidence.of("1200 bottles, founded 1998")
                .statesAltitude(VineyardAltitude.of(1200, 1200))).isFalse();
        assertThat(CatalogSourceEvidence.of("Vineyards at 1.050 m.s.n.m. and 1100 masl")
                .statesAltitude(VineyardAltitude.of(1050, 1100))).isTrue();
        assertThat(CatalogSourceEvidence.of("planted 3,280 feet above sea level")
                .statesAltitude(VineyardAltitude.of(1000, 1000))).isTrue();
        assertThat(CatalogSourceEvidence.of("planted 5,000 ft above sea level")
                .statesAltitude(VineyardAltitude.of(1000, 1000))).isFalse();
        assertThat(CatalogSourceEvidence.of("de 950 a 1.100 m de altura")
                .statesAltitude(VineyardAltitude.of(950, 1100))).isTrue();
    }

    @Test
    void readsNothingFromAnEmptyPage() {
        CatalogSourceEvidence empty = CatalogSourceEvidence.of(null);

        assertThat(empty.mentionsWine("Piedra Parada", "Patagonian Wines")).isFalse();
        assertThat(empty.statesAltitude(VineyardAltitude.of(900, 900))).isFalse();
    }
}
