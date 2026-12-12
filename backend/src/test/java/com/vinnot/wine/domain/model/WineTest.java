package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.shared.domain.valueobject.AltitudeRange;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.Rating;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.wine.domain.valueobject.WineType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WineTest {

    @Test
    void createsAnActiveUnfeaturedWineWithAnInitialRating() {
        Wine wine = Wine.create(
                "  Reserva  ", UUID.randomUUID(), WineType.RED, UUID.randomUUID());

        assertThat(wine.getName()).isEqualTo("Reserva");
        assertThat(wine.isActive()).isTrue();
        assertThat(wine.isFeatured()).isFalse();
        assertThat(wine.getRating()).isEqualTo(Rating.initial());
    }

    @Test
    void copiesMutableCatalogCollections() {
        Wine wine = wine();
        List<String> grapes = new ArrayList<>(List.of("Malbec"));
        List<String> allergens = new ArrayList<>(List.of("Sulfites"));

        wine.updateGrapes(grapes);
        wine.updateAllergens(allergens);
        grapes.add("Cabernet Sauvignon");
        allergens.clear();

        assertThat(wine.getGrapes()).containsExactly("Malbec");
        assertThat(wine.getAllergens()).containsExactly("Sulfites");
    }

    @Test
    void updatesBusinessCharacteristicsAndLifecycle() {
        Wine wine = wine();
        wine.updateBasicInfo("New name", 2020, "Reserve", "Description");
        wine.updateDescriptions("Descripción", "Description");
        wine.updateFoodPairing("Asado");
        wine.updateTasteProfile(70, 80, 90, 10);
        wine.updateRating(Rating.of(new BigDecimal("4.5"), 10));
        wine.toggleFeatured();
        wine.deactivate();

        assertThat(wine.getName()).isEqualTo("New name");
        assertThat(wine.getVintage()).isEqualTo(2020);
        assertThat(wine.getDescriptionEn()).isEqualTo("Description");
        assertThat(wine.getFoodPairing()).isEqualTo("Asado");
        assertThat(wine.getTasteProfile().getBody()).isEqualTo(90);
        assertThat(wine.getRating().getCount()).isEqualTo(10);
        assertThat(wine.isFeatured()).isTrue();
        assertThat(wine.isActive()).isFalse();
    }

    @Test
    void rejectsBlankIdentityAndMissingRequiredUpdates() {
        assertThatThrownBy(() -> Wine.create(
                " ", UUID.randomUUID(), WineType.RED, UUID.randomUUID()))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("INVALID_WINE_NAME");

        Wine wine = wine();
        assertThatThrownBy(() -> wine.updateRating(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> wine.updateOrigin(null, null))
                .isInstanceOf(NullPointerException.class);
    }

    /** #568 S3: the grape list always follows the composition, highest share first. */
    @Test
    void aGrapeCompositionSetsTheGrapesAndRemovingItKeepsThem() {
        Wine wine = wine();
        wine.updateGrapeComposition(GrapeComposition.of(List.of(new Share("Pinot Noir", 30), new Share("Merlot", 70))));

        assertThat(wine.getGrapes()).containsExactly("Merlot", "Pinot Noir");
        assertThat(wine.getGrapeComposition().describe()).isEqualTo("70% Merlot, 30% Pinot Noir");

        wine.updateGrapeComposition(null);
        assertThat(wine.getGrapeComposition()).isNull();
        assertThat(wine.getGrapes()).containsExactly("Merlot", "Pinot Noir");
    }

    @Test
    void updatingTheGrapesKeepsTheSharesOnlyWhileTheyNameTheSameGrapes() {
        Wine wine = wine();
        wine.updateGrapeComposition(GrapeComposition.of(List.of(new Share("Merlot", 70), new Share("Pinot Noir", 30))));

        wine.updateGrapes(List.of("pinot noir", "MERLOT"));
        assertThat(wine.getGrapes()).as("the composition order wins").containsExactly("Merlot", "Pinot Noir");
        assertThat(wine.getGrapeComposition()).isNotNull();

        wine.updateGrapes(List.of("Merlot", "Pinot Noir", "Malbec"));
        assertThat(wine.getGrapes()).containsExactly("Merlot", "Pinot Noir", "Malbec");
        assertThat(wine.getGrapeComposition()).isNull();

        wine.updateGrapes(null);
        assertThat(wine.getGrapes()).isEmpty();
    }

    @Test
    void storedSharesFillAnEmptyGrapeListAndTheVineyardAltitudeIsKept() {
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Blend").wineType(WineType.RED)
                .grapeComposition(GrapeComposition.ofNames(List.of("Malbec", "Syrah")))
                .vineyardAltitude(VineyardAltitude.of(900, 1100))
                .regionAltitudeRange(new AltitudeRange(900, 1700, 1100)).build();

        assertThat(wine.getGrapes()).containsExactly("Malbec", "Syrah");
        assertThat(wine.getVineyardAltitude()).isEqualTo(VineyardAltitude.of(900, 1100));
        assertThat(wine.getRegionAltitudeRange()).isEqualTo(new AltitudeRange(900, 1700, 1100));

        wine.updateVineyardAltitude(null);
        assertThat(wine.getVineyardAltitude()).isNull();
    }

    @Test
    void sharesFromAnEditorSetTheGrapesAndAnEmptyListRemovesEveryGrape() {
        Wine wine = wine();
        wine.updateGrapeShares(List.of(new Share("Malbec", null), new Share("Syrah", null)));
        assertThat(wine.getGrapes()).containsExactly("Malbec", "Syrah");
        assertThat(wine.getGrapeComposition().hasPercentages()).isFalse();

        wine.updateGrapeShares(List.of());
        assertThat(wine.getGrapes()).isEmpty();
        assertThat(wine.getGrapeComposition()).isNull();
    }

    private Wine wine() {
        return Wine.create(
                "Wine", UUID.randomUUID(), WineType.RED, UUID.randomUUID());
    }
}
