package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidPostCopyException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The closed spot illustration catalog (#556 S59e, S59f). */
class SpotKeyTest {

    @Test
    void theCatalogHoldsEveryPlannedSpotWithAUniqueKebabCaseCode() {
        assertThat(SpotKey.values()).hasSize(40);
        assertThat(Arrays.stream(SpotKey.values()).map(SpotKey::code)).doesNotHaveDuplicates()
                .allMatch(code -> code.matches("[a-z]+(-[a-z]+)*"))
                .contains("soil-limestone", "soil-slate", "sun-climate", "relief-altitude", "steel-tank", "map-vineyard", "vine-winter",
                        "thermometer", "grape-cabernet-sauvignon", "grape-torrontes", "glass-orange", "aroma-wood", "food-cheese", "food-dessert");
    }

    @Test
    void everySpotIsNamedInBothLanguages() {
        assertThat(SpotKey.SOIL_LIMESTONE.label(PostLanguage.ES)).isEqualTo("Suelo calcáreo");
        assertThat(SpotKey.SOIL_LIMESTONE.label(PostLanguage.EN)).isEqualTo("Limestone soil");
        assertThat(SpotKey.GRAPE_TORRONTES.label(PostLanguage.ES)).isEqualTo("Uva Torrontés");
        for (PostLanguage language : PostLanguage.values()) {
            assertThat(Arrays.stream(SpotKey.values()).map(spot -> spot.label(language))).doesNotHaveDuplicates()
                    .allMatch(label -> !label.isBlank());
        }
    }

    @Test
    void aCodeIsReadIgnoringCaseAndAnUnknownOneIsEmptyOrInvalid() {
        assertThat(SpotKey.find(" Soil-Clay ")).contains(SpotKey.SOIL_CLAY);
        assertThat(SpotKey.find("pizza")).isEmpty();
        assertThat(SpotKey.find(" ")).isEmpty();
        assertThat(SpotKey.find(null)).isEmpty();
        assertThat(SpotKey.fromCode("food-fish")).isEqualTo(SpotKey.FOOD_FISH);
        assertThat(SpotKey.fromCode("")).isNull();
        assertThatThrownBy(() -> SpotKey.fromCode("food-pizza")).isInstanceOf(InvalidPostCopyException.class)
                .hasMessageContaining("unknown spot food-pizza");
    }
}
