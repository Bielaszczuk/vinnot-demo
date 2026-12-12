package com.vinnot.ai.application.service;

import com.vinnot.ai.domain.model.WineColorEvidence;
import com.vinnot.shared.domain.valueobject.AltitudeRange;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.PriceRange;
import com.vinnot.wine.domain.valueobject.Rating;
import com.vinnot.wine.domain.valueobject.ServingTemperature;
import com.vinnot.wine.domain.valueobject.TasteProfile;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.wine.domain.valueobject.WineType;
import com.vinnot.winery.domain.model.Winery;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WineCatalogFactsTest {

    @Test
    void listsEveryDistinguishingFactInPromptOrderPreferringTheWineOrigin() {
        UUID wineryId = UUID.randomUUID();
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Single Vineyard").wineryId(wineryId)
                .wineType(WineType.RED).vintage(2021).style(" Seco ").regionName("Gualtallary")
                .countryName("Argentina").descriptionEs("Fruta negra").descriptionEn("Black fruit")
                .grapes(List.of("Malbec", "Cabernet Franc")).alcoholContent(new BigDecimal("14.0"))
                .priceRange(PriceRange.of(new BigDecimal("40.00"), new BigDecimal("55")))
                .servingTemperature(ServingTemperature.of(15, 17)).natural(true).foodPairing("Hongos")
                .tasteProfile(TasteProfile.of(60, 70, 80, 5))
                .rating(Rating.of(new BigDecimal("4.3"), 812)).build();
        Winery winery = Winery.builder().id(wineryId).name("Producer").regionName("Mendoza")
                .countryName("Chile").subregion(" Tupungato ").establishedYear(1998)
                .descriptionEs("p".repeat(500)).build();

        assertThat(WineCatalogFacts.of(wine, winery)).extracting(WineCatalogFacts.Fact::render).containsExactly(
                "Name: Single Vineyard", "Type: red", "Vintage: 2021", "Winery: Producer", "Region: Gualtallary",
                "Country: Argentina", "Winery subregion: Tupungato", "Winery founded: 1998",
                "Winery profile: " + "p".repeat(400) + "…", "Style: Seco", "Description (es): Fruta negra",
                "Description (en): Black fruit", "Grapes: Malbec, Cabernet Franc", "Alcohol: 14.0%",
                "Catalog price range: 40-55", "Catalog serving temperature: 15-17 °C", "Natural wine: yes",
                "Known food pairings: Hongos", "Acidity score: 60/100", "Tannin score: 70/100",
                "Body score: 80/100", "Sweetness score: 5/100");
        assertThat(WineCatalogFacts.hasCatalogPrice(wine)).isTrue();
    }

    @Test
    void leavesTheVinnotUserRatingOutOfEveryPrompt() {
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Rated").wineType(WineType.RED).vintage(2020)
                .tasteProfile(TasteProfile.of(60, 70, 80, 5))
                .rating(Rating.of(new BigDecimal("5"), 2)).build();

        assertThat(WineCatalogFacts.of(wine, null)).extracting(WineCatalogFacts.Fact::render)
                .contains("Name: Rated", "Vintage: 2020", "Sweetness score: 5/100")
                .noneMatch(fact -> fact.toLowerCase().contains("rating"));
    }

    @Test
    void keepsTheAlwaysPresentLabelsBlankAndOmitsUnknownOptionalFacts() {
        Wine wine = Wine.create("Sparse", null, WineType.WHITE, UUID.randomUUID());

        assertThat(WineCatalogFacts.of(wine, null)).extracting(WineCatalogFacts.Fact::render).containsExactly(
                "Name: Sparse", "Type: white", "Winery: ", "Region: ", "Country: ");
        assertThat(WineCatalogFacts.hasCatalogPrice(wine)).isFalse();
    }

    @Test
    void handsTheColorFactsWithTheWineOriginFirstAndTheWineryAsFallback() {
        UUID wineryId = UUID.randomUUID();
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Altura").wineryId(wineryId).wineType(WineType.RED)
                .vintage(2021).style("Roble").grapes(List.of("Malbec")).tasteProfile(TasteProfile.of(60, 70, 80, 5))
                .build();
        Winery winery = Winery.builder().id(wineryId).name("Producer").regionName("Mendoza").countryName("Argentina")
                .subregion("Tupungato").build();

        assertThat(WineCatalogFacts.colorFacts(wine, winery)).isEqualTo(new WineColorEvidence.Facts(
                "Altura", "Roble", "RED", List.of("Malbec"), "Mendoza", "Tupungato", "Argentina", 2021, 5));
        assertThat(WineCatalogFacts.colorFacts(Wine.create("Bare", null, WineType.WHITE, null), null))
                .isEqualTo(new WineColorEvidence.Facts("Bare", null, "WHITE", List.of(), "", null, "", null, null));
    }
    /** The region's average vineyard altitude is a regional reference for wines that state no altitude (#563 S5). */
    @Test
    void handsTheRegionalAverageAltitudeOfTheRegionTheFactsName() {
        Wine uco = Wine.builder().id(UUID.randomUUID()).name("Altura").wineType(WineType.RED)
                .regionName("Valle de Uco").regionAverageAltitudeMeters(1150).build();
        assertThat(WineCatalogFacts.profileFacts(uco, null)).extracting(WineCatalogFacts.Fact::render).containsSubsequence(
                "Country: ",
                "Typical regional vineyard altitude: about 1150 m (regional average, not this wine's own vineyard)");
        assertThat(WineCatalogFacts.of(uco, null)).extracting(WineCatalogFacts.Fact::render)
                .as("comparisons keep the shared facts").noneMatch(fact -> fact.contains("altitude"));
        assertThat(WineCatalogFacts.colorFacts(uco, null).regionAltitudeMeters()).isEqualTo(1150);

        UUID wineryId = UUID.randomUUID();
        Winery mendoza = Winery.builder().id(wineryId).name("Producer").regionName("Mendoza")
                .regionAverageAltitudeMeters(900).build();
        Wine noRegion = Wine.builder().id(UUID.randomUUID()).name("Bare").wineryId(wineryId).wineType(WineType.RED)
                .build();
        assertThat(WineCatalogFacts.profileFacts(noRegion, mendoza)).extracting(WineCatalogFacts.Fact::render).contains(
                "Typical regional vineyard altitude: about 900 m (regional average, not this wine's own vineyard)");
        assertThat(WineCatalogFacts.colorFacts(noRegion, mendoza).regionAltitudeMeters()).isEqualTo(900);

        Wine ownRegion = Wine.builder().id(UUID.randomUUID()).name("Llano").wineryId(wineryId)
                .wineType(WineType.RED).regionName("Córdoba").build();
        assertThat(WineCatalogFacts.profileFacts(ownRegion, mendoza)).extracting(WineCatalogFacts.Fact::render)
                .as("a wine's own region never borrows the altitude of the winery's region")
                .noneMatch(fact -> fact.contains("altitude"));
        assertThat(WineCatalogFacts.colorFacts(ownRegion, mendoza).regionAltitudeMeters()).isNull();
    }

    /** #568 S3: grapes with a known share read "70% Merlot, 30% Pinot Noir" in the profile and comparisons. */
    @Test
    void writesEachGrapeWithItsShareWhenTheCatalogKnowsIt() {
        Wine blend = Wine.builder().id(UUID.randomUUID()).name("Piedra Parada Red Blend").wineType(WineType.RED)
                .grapeComposition(GrapeComposition.of(List.of(new Share("Pinot Noir", 30), new Share("Merlot", 70))))
                .build();
        Wine namesOnly = Wine.builder().id(UUID.randomUUID()).name("Corte").wineType(WineType.RED)
                .grapes(List.of("Malbec", "Syrah")).grapeComposition(GrapeComposition.ofNames(List.of("Malbec", "Syrah")))
                .build();

        assertThat(WineCatalogFacts.of(blend, null)).extracting(WineCatalogFacts.Fact::render)
                .contains("Grapes: 70% Merlot, 30% Pinot Noir");
        assertThat(WineCatalogFacts.of(namesOnly, null)).extracting(WineCatalogFacts.Fact::render)
                .as("without shares the fact keeps its plain list").contains("Grapes: Malbec, Syrah");
    }

    /** #568 S4 / #567 S5: the wine's own vineyards first, then the region's range, then the region's average. */
    @Test
    void prefersTheWinesOwnAltitudeThenTheRegionRangeThenTheRegionAverage() {
        Wine own = Wine.builder().id(UUID.randomUUID()).name("Altura").wineType(WineType.RED).regionName("Valle de Uco")
                .regionAverageAltitudeMeters(1150).regionAltitudeRange(new AltitudeRange(900, 1700, 1100))
                .vineyardAltitude(VineyardAltitude.of(1350, 1450)).build();
        assertThat(WineCatalogFacts.profileFacts(own, null)).extracting(WineCatalogFacts.Fact::render).containsSubsequence(
                "Country: ", "Vineyard altitude: between 1350 and 1450 m (this wine's own vineyards)");

        Wine range = Wine.builder().id(UUID.randomUUID()).name("Altura").wineType(WineType.RED).regionName("Valle de Uco")
                .regionAverageAltitudeMeters(1150).regionAltitudeRange(new AltitudeRange(900, 1700, 1100)).build();
        assertThat(WineCatalogFacts.profileFacts(range, null)).extracting(WineCatalogFacts.Fact::render).contains(
                "Typical regional vineyard altitude: vineyards between 900 and 1700 m, typically 1100 m "
                        + "(regional range, not this wine's own vineyard)");
        assertThat(WineCatalogFacts.colorFacts(range, null).regionAltitudeMeters())
                .as("the color cues keep the regional average").isEqualTo(1150);

        UUID wineryId = UUID.randomUUID();
        Winery cafayate = Winery.builder().id(wineryId).name("Producer").regionName("Valle de Cafayate")
                .regionAltitudeRange(new AltitudeRange(1683, 2000, null)).build();
        Wine bare = Wine.builder().id(UUID.randomUUID()).name("Bare").wineryId(wineryId).wineType(WineType.RED).build();
        assertThat(WineCatalogFacts.profileFacts(bare, cafayate)).extracting(WineCatalogFacts.Fact::render).contains(
                "Typical regional vineyard altitude: vineyards between 1683 and 2000 m "
                        + "(regional range, not this wine's own vineyard)");
        assertThat(WineCatalogFacts.profileFacts(bare, null)).extracting(WineCatalogFacts.Fact::render)
                .noneMatch(fact -> fact.contains("altitude"));
        assertThat(WineCatalogFacts.of(own, null)).extracting(WineCatalogFacts.Fact::render)
                .as("comparisons keep the shared facts").noneMatch(fact -> fact.contains("altitude"));
    }
}
