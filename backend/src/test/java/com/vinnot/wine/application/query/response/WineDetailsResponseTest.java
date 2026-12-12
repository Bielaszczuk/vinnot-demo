package com.vinnot.wine.application.query.response;

import com.vinnot.wine.application.port.out.WineProfileOverviewPort;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.valueobject.WineType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The catalog keeps one free-text food pairing, written in Spanish, while AI profiles carry pairings per language
 * (#556, QW2-15: the English page showed "Mariscos, Sushi"). The detail names the language of the free text so a
 * client shows it only to readers of that language and uses the profile pairings for the others.
 */
class WineDetailsResponseTest {

    @Test
    void namesTheLanguageOfTheCatalogFoodPairing() {
        Wine wine = wine();
        wine.updateFoodPairing("Mariscos, Sushi");
        Map<String, WineProfileOverviewPort.Overview> overview = Map.of("en", new WineProfileOverviewPort.Overview(
                "Fresh", null, null, null, null, List.of("Seafood", "Sushi")));

        WineDetailsResponse response = WineDetailsResponse.fromDomain(wine, "Bodega", null, null, false, null,
                overview);

        assertThat(response.foodPairing()).isEqualTo("Mariscos, Sushi");
        assertThat(response.foodPairingLanguage()).isEqualTo("es");
        assertThat(response.profileOverview().get("en").foodPairings()).containsExactly("Seafood", "Sushi");
    }

    @Test
    void aWineWithoutFreeTextPairingHasNoPairingLanguage() {
        Wine wine = wine();
        assertThat(WineDetailsResponse.fromDomain(wine, "Bodega", null, null, false, null).foodPairingLanguage())
                .isNull();
        wine.updateFoodPairing("  ");
        assertThat(WineDetailsResponse.fromDomain(wine, "Bodega", null, null, false, null).foodPairingLanguage())
                .isNull();
    }

    private static Wine wine() {
        return Wine.create("Vino", UUID.randomUUID(), WineType.WHITE, UUID.randomUUID());
    }
}
