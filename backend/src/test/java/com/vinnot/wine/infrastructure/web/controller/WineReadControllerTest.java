package com.vinnot.wine.infrastructure.web.controller;

import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.port.in.GetFeaturedWinesUseCase;
import com.vinnot.wine.application.port.in.GetPopularWinesUseCase;
import com.vinnot.wine.application.port.in.GetRecentWinesUseCase;
import com.vinnot.wine.application.port.in.GetRecommendedWinesUseCase;
import com.vinnot.wine.application.port.in.GetSimilarWinesUseCase;
import com.vinnot.wine.application.port.in.GetTopRatedWinesUseCase;
import com.vinnot.wine.application.port.in.GetWineByIdUseCase;
import com.vinnot.wine.application.port.in.GetWineHighlightsUseCase;
import com.vinnot.wine.application.port.in.SearchWinesUseCase;
import com.vinnot.wine.application.query.response.WineSummaryResponse;
import com.vinnot.wine.infrastructure.web.policy.PublicWineCatalogAccessPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The catalog search page tells clients whether its total is exact (#556): search totals are counted only up to
 * the page that was read, so they are a lower bound while more wines follow.
 */
class WineReadControllerTest {

    private final SearchWinesUseCase searchWines = mock(SearchWinesUseCase.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        WineReadController controller = new WineReadController(
                mock(GetWineByIdUseCase.class), searchWines, mock(GetFeaturedWinesUseCase.class),
                mock(GetTopRatedWinesUseCase.class), mock(GetRecentWinesUseCase.class),
                mock(GetSimilarWinesUseCase.class), mock(GetPopularWinesUseCase.class),
                mock(GetRecommendedWinesUseCase.class), new PublicWineCatalogAccessPolicy(),
                mock(GetWineHighlightsUseCase.class));
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void searchMarksALowerBoundTotalAsNotExact() throws Exception {
        when(searchWines.execute(any())).thenReturn(PageResult.of(List.of(wine("Alta")), 0, 20, 21));

        mvc.perform(get("/wines").param("search", "alta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].name").value("Alta"))
                .andExpect(jsonPath("$.content[0].name").value("Alta"))
                .andExpect(jsonPath("$.totalItems").value(21))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.totalExact").value(false));
    }

    @Test
    void searchAliasMarksTheLastPageTotalAsExact() throws Exception {
        when(searchWines.execute(any())).thenReturn(PageResult.of(List.of(wine("Gran")), 1, 20, 21));

        mvc.perform(get("/wines/search").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pageNumber").value(1))
                .andExpect(jsonPath("$.totalItems").value(21))
                .andExpect(jsonPath("$.last").value(true))
                .andExpect(jsonPath("$.totalExact").value(true));
    }

    @Test
    void searchMarksACappedPublicWindowAsNotExact() throws Exception {
        when(searchWines.execute(any())).thenReturn(PageResult.of(List.of(wine("Icono")), 0, 20, 1_720_000));

        mvc.perform(get("/wines"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(500))
                .andExpect(jsonPath("$.totalExact").value(false));
    }

    private static WineSummaryResponse wine(String name) {
        return new WineSummaryResponse(UUID.randomUUID(), name, null, null, 2020, "RED", null, List.of(), null,
                null, null, BigDecimal.ZERO, 0, null, null, false, true, null, null, null);
    }
}
