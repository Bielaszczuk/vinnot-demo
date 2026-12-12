package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WineCatalogSuggestionTest {

    private static final UUID WINE = UUID.randomUUID();
    private static final UUID REVIEWER = UUID.randomUUID();
    private static final WineCatalogSuggestionSource WINERY_PAGE =
            new WineCatalogSuggestionSource("https://www.patagonianwines.com.ar/piedra-parada", "Piedra Parada");
    private static final WineCatalogSuggestionSource SHOP_PAGE =
            new WineCatalogSuggestionSource("https://tienda.example.com/piedra", null);

    @Test
    void storesEveryGrapeWithItsShareAndTheVerifiedSources() {
        var suggestion = WineCatalogSuggestion.proposeGrapes(WINE, "Piedra Parada Red Blend", false,
                GrapeComposition.of(List.of(new Share("Pinot Noir", 30), new Share("Merlot", 70))),
                List.of(WINERY_PAGE, SHOP_PAGE, WINERY_PAGE), Instant.now());

        assertThat(suggestion.getField()).isEqualTo(WineCatalogSuggestionField.GRAPES);
        assertThat(suggestion.getProposedValue()).isEqualTo("Merlot, Pinot Noir");
        assertThat(suggestion.proposedValues()).containsExactly("Merlot", "Pinot Noir");
        assertThat(suggestion.getComposition().describe()).isEqualTo("70% Merlot, 30% Pinot Noir");
        assertThat(suggestion.getAltitude()).isNull();
        assertThat(suggestion.getSources()).containsExactly(WINERY_PAGE, SHOP_PAGE);
        assertThat(suggestion.getConfidence()).isEqualTo(WineCatalogSuggestionConfidence.HIGH);
        assertThat(suggestion.getStatus()).isEqualTo(WineCatalogSuggestionStatus.PENDING);
        assertThat(suggestion.getReviewedBy()).isNull();
    }

    /** #568 S2: a blend never gets a single-grape suggestion. */
    @Test
    void discardsASingleGrapeForAWineNamedOrLabelledAsABlend() {
        GrapeComposition single = GrapeComposition.ofNames(List.of("Pinot Noir"));
        for (String name : List.of("Piedra Parada Red Blend", "WHITE BLEND", "Gran Corte", "Assemblage No 1",
                "Ensamblaje Andino", "Coupage Reserva", "Blénd")) {
            assertThatThrownBy(() -> WineCatalogSuggestion.proposeGrapes(WINE, name, false, single,
                    List.of(WINERY_PAGE), Instant.now()))
                    .isInstanceOf(DomainException.class).extracting("code")
                    .isEqualTo(WineCatalogSuggestion.BLEND_NEEDS_SEVERAL_GRAPES);
        }
        assertThatThrownBy(() -> WineCatalogSuggestion.proposeGrapes(WINE, "Piedra Parada", true, single,
                List.of(WINERY_PAGE), Instant.now())).isInstanceOf(DomainException.class);
        assertThat(WineCatalogSuggestion.proposeGrapes(WINE, "Cortez Malbec", false, single, List.of(WINERY_PAGE),
                Instant.now()).proposedValues()).containsExactly("Pinot Noir");
        assertThat(WineCatalogSuggestion.isBlendName(null)).isFalse();
        assertThat(WineCatalogSuggestion.isBlendName("Blendado")).isFalse();
    }

    @Test
    void aBlendWordInTheGrapesIsAPlaceholderThatLeavesTheGrapesUnknown() {
        assertThat(WineCatalogSuggestion.lacksRealGrapes(List.of())).isTrue();
        assertThat(WineCatalogSuggestion.lacksRealGrapes(null)).isTrue();
        for (List<String> grapes : List.of(List.of("Blend"), List.of("Red Blend"), List.of("CORTE"),
                List.of("Malbec", "Assemblage"), List.of("Ensamblaje", "Coupage"), List.of("Blénd"))) {
            assertThat(WineCatalogSuggestion.lacksRealGrapes(grapes)).as(grapes.toString()).isTrue();
        }
        assertThat(WineCatalogSuggestion.lacksRealGrapes(List.of("Malbec", "Cortese", "Tinto Cão"))).isFalse();
        assertThat(WineCatalogSuggestion.realGrapes(List.of("Malbec", "Blend", "Cortese")))
                .containsExactly("Malbec", "Cortese");
        assertThat(WineCatalogSuggestion.realGrapes(null)).isEmpty();
    }

    @Test
    void anAltitudeSuggestionCarriesTheRangeAndOneSourceIsMediumConfidence() {
        var range = WineCatalogSuggestion.proposeAltitude(WINE, VineyardAltitude.of(900, 1700), List.of(WINERY_PAGE),
                Instant.now());
        var single = WineCatalogSuggestion.proposeAltitude(WINE, VineyardAltitude.of(1200, 1200),
                List.of(SHOP_PAGE, new WineCatalogSuggestionSource("https://shop.example.com/other", "Other")),
                Instant.now());

        assertThat(range.getProposedValue()).isEqualTo("900-1700 m");
        assertThat(range.proposedValues()).containsExactly("900-1700 m");
        assertThat(range.getAltitude()).isEqualTo(VineyardAltitude.of(900, 1700));
        assertThat(range.getComposition()).isNull();
        assertThat(range.getConfidence()).isEqualTo(WineCatalogSuggestionConfidence.MEDIUM);
        assertThat(single.getProposedValue()).isEqualTo("1200 m");
        assertThat(single.getConfidence()).isEqualTo(WineCatalogSuggestionConfidence.MEDIUM);
    }

    @Test
    void aRegionOrCountryTakesOneNonBlankValue() {
        assertThat(WineCatalogSuggestion.proposeName(WINE, WineCatalogSuggestionField.REGION, " Valle de Uco ",
                List.of(WINERY_PAGE), Instant.now()).proposedValues()).containsExactly("Valle de Uco");
        assertThatThrownBy(() -> WineCatalogSuggestion.proposeName(WINE, WineCatalogSuggestionField.COUNTRY, " ",
                List.of(WINERY_PAGE), Instant.now())).isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_CATALOG_SUGGESTION");
        assertThatThrownBy(() -> WineCatalogSuggestion.proposeName(WINE, WineCatalogSuggestionField.GRAPES, "Malbec",
                List.of(WINERY_PAGE), Instant.now())).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> WineCatalogSuggestion.proposeName(WINE, WineCatalogSuggestionField.COUNTRY,
                "x".repeat(301), List.of(WINERY_PAGE), Instant.now())).isInstanceOf(DomainException.class);
    }

    /** #568 S1: nothing is stored without at least one verified source. */
    @Test
    void refusesASuggestionWithoutAVerifiedSource() {
        assertThatThrownBy(() -> WineCatalogSuggestion.proposeName(WINE, WineCatalogSuggestionField.REGION, "Mendoza",
                List.of(), Instant.now())).isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo(WineCatalogSuggestion.UNVERIFIED);
        assertThatThrownBy(() -> WineCatalogSuggestion.proposeAltitude(WINE, VineyardAltitude.of(900, 900), null,
                Instant.now())).isInstanceOf(DomainException.class);
    }

    @Test
    void keepsAtMostFiveSources() {
        List<WineCatalogSuggestionSource> sources = IntStream.range(0, 8)
                .mapToObj(i -> new WineCatalogSuggestionSource("https://site" + i + ".example.org/page", null)).toList();

        assertThat(WineCatalogSuggestion.proposeName(WINE, WineCatalogSuggestionField.REGION, "Mendoza", sources,
                Instant.now()).getSources()).hasSize(WineCatalogSuggestion.MAX_SOURCES);
    }

    @Test
    void isReviewedOnceAndRecordsWhoDecided() {
        var suggestion = WineCatalogSuggestion.proposeName(WINE, WineCatalogSuggestionField.COUNTRY, "Argentina",
                List.of(WINERY_PAGE), Instant.now());
        Instant now = Instant.now();

        suggestion.reject(REVIEWER, now);

        assertThat(suggestion.getStatus()).isEqualTo(WineCatalogSuggestionStatus.REJECTED);
        assertThat(suggestion.getReviewedBy()).isEqualTo(REVIEWER);
        assertThat(suggestion.getReviewedAt()).isEqualTo(now);
        assertThatThrownBy(() -> suggestion.approve(REVIEWER, now))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("CATALOG_SUGGESTION_ALREADY_REVIEWED");
    }

    @Test
    void refusesAValueLongerThanTheStoredLimitAndRestoresAStoredOne() {
        List<String> grapes = IntStream.range(0, 40).mapToObj(i -> "Grape number " + i).toList();
        assertThatThrownBy(() -> WineCatalogSuggestion.proposeGrapes(WINE, "Reserva", false,
                GrapeComposition.ofNames(grapes), List.of(WINERY_PAGE), Instant.now()))
                .isInstanceOf(DomainException.class).extracting("code").isEqualTo("INVALID_CATALOG_SUGGESTION");

        UUID id = UUID.randomUUID();
        Instant created = Instant.parse("2026-11-17T21:00:00Z");
        var restored = WineCatalogSuggestion.restore(id, WINE, WineCatalogSuggestionField.REGION, "Mendoza", null,
                null, List.of(), WineCatalogSuggestionConfidence.MEDIUM, WineCatalogSuggestionStatus.APPROVED, created,
                REVIEWER, created);
        assertThat(restored.getId()).isEqualTo(id);
        assertThat(restored.getStatus()).isEqualTo(WineCatalogSuggestionStatus.APPROVED);
        assertThat(restored.getReviewedBy()).isEqualTo(REVIEWER);
        assertThat(restored.getSources()).isEmpty();
        assertThat(restored.proposedValues()).containsExactly("Mendoza");
        assertThat(WineCatalogSuggestion.restore(id, WINE, WineCatalogSuggestionField.REGION, "Mendoza", null, null,
                null, null, WineCatalogSuggestionStatus.PENDING, created, null, null).getSources()).isEmpty();
    }
}
