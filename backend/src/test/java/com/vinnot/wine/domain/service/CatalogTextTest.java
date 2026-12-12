package com.vinnot.wine.domain.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogTextTest {

    @Test
    void comparesWithoutCaseAccentsOrPunctuation() {
        assertThat(CatalogText.normalize("  Ensamblaje — TORRONTÉS, 2021! ")).isEqualTo("ensamblaje torrontes 2021");
        assertThat(CatalogText.normalize(null)).isEmpty();
        assertThat(CatalogText.containsPhrase("vino de valle de uco", "Valle de Uco")).isTrue();
        assertThat(CatalogText.containsPhrase("vino de valle de ucovino", "Valle de Uco")).isFalse();
        assertThat(CatalogText.containsPhrase("vino", " ")).isFalse();
    }
}
