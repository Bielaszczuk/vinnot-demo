package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WineCatalogSuggestionSourceTest {

    @Test
    void keepsAnHttpsAddressAndATidyTitle() {
        var source = new WineCatalogSuggestionSource(" https://www.Bodega.com.ar/vinos ", "  Red   Blend\n2021  ");

        assertThat(source.url()).isEqualTo("https://www.Bodega.com.ar/vinos");
        assertThat(source.title()).isEqualTo("Red Blend 2021");
        assertThat(new WineCatalogSuggestionSource("https://a.example.com/", " ").title()).isNull();
        assertThat(new WineCatalogSuggestionSource("https://a.example.com/", "t".repeat(400)).title())
                .hasSize(WineCatalogSuggestionSource.MAX_TITLE_LENGTH);
    }

    @Test
    void refusesAnythingButAnHttpsAddressWithAHost() {
        for (String url : List.of("http://example.com/", "ftp://example.com/", "https:///path", "not a url",
                "https://example.com/" + "a".repeat(WineCatalogSuggestionSource.MAX_URL_LENGTH))) {
            assertThatThrownBy(() -> new WineCatalogSuggestionSource(url, null))
                    .isInstanceOf(DomainException.class).extracting("code")
                    .isEqualTo(WineCatalogSuggestionSource.INVALID);
        }
        assertThatThrownBy(() -> new WineCatalogSuggestionSource(null, null)).isInstanceOf(DomainException.class);
    }

    @Test
    void namesTheRegistrableDomainOfItsHost() {
        assertThat(new WineCatalogSuggestionSource("https://www.patagonianwines.com.ar/x", null).registrableDomain())
                .isEqualTo("patagonianwines.com.ar");
        assertThat(new WineCatalogSuggestionSource("https://shop.example.co.uk/x", null).registrableDomain())
                .isEqualTo("example.co.uk");
        assertThat(new WineCatalogSuggestionSource("https://blog.vinos.com/x", null).registrableDomain())
                .isEqualTo("vinos.com");
        assertThat(new WineCatalogSuggestionSource("https://localhost/x", null).registrableDomain())
                .isEqualTo("localhost");
    }

    @Test
    void twoSourcesOnDistinctDomainsAreHighConfidence() {
        var winery = new WineCatalogSuggestionSource("https://www.bodega.com.ar/a", null);
        var sameSite = new WineCatalogSuggestionSource("https://tienda.bodega.com.ar/b", null);
        var press = new WineCatalogSuggestionSource("https://www.diario.com/c", null);

        assertThat(WineCatalogSuggestionConfidence.fromSources(List.of(winery, sameSite)))
                .isEqualTo(WineCatalogSuggestionConfidence.MEDIUM);
        assertThat(WineCatalogSuggestionConfidence.fromSources(List.of(winery, press)))
                .isEqualTo(WineCatalogSuggestionConfidence.HIGH);
        assertThat(WineCatalogSuggestionConfidence.fromSources(List.of(winery)))
                .isEqualTo(WineCatalogSuggestionConfidence.MEDIUM);
    }
}
