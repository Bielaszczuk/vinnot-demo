package com.vinnot.wine.infrastructure.web.controller;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.shared.infrastructure.web.GlobalExceptionHandler;
import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand;
import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand.Decision;
import com.vinnot.wine.application.port.in.ListPendingWineCatalogSuggestionsUseCase;
import com.vinnot.wine.application.port.in.ReviewWineCatalogSuggestionUseCase;
import com.vinnot.wine.application.query.model.ListPendingWineCatalogSuggestionsQuery;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.CatalogMatch;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse.Source;
import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP contract of the catalog suggestion review (#563). */
class WineCatalogSuggestionAdminControllerTest {

    private static final UUID REVIEWER = UUID.randomUUID();
    private static final UUID SUGGESTION = UUID.randomUUID();
    private static final UUID MENDOZA = UUID.randomUUID();

    private final ListPendingWineCatalogSuggestionsUseCase listUseCase = mock(ListPendingWineCatalogSuggestionsUseCase.class);
    private final ReviewWineCatalogSuggestionUseCase reviewUseCase = mock(ReviewWineCatalogSuggestionUseCase.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new WineCatalogSuggestionAdminController(listUseCase, reviewUseCase))
                .setCustomArgumentResolvers(principalResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void isRestrictedToAdminsAndModeratorsLikeTheOtherAdminWineEndpoints() {
        assertThat(WineCatalogSuggestionAdminController.class.getAnnotation(PreAuthorize.class).value())
                .isEqualTo(WineSubmissionAdminController.class.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasAnyRole('ADMIN', 'MODERATOR')");
    }

    @Test
    void listsPendingSuggestionsAsAPage() throws Exception {
        when(listUseCase.execute(new ListPendingWineCatalogSuggestionsQuery(2, 10)))
                .thenReturn(PageResult.of(List.of(response(WineCatalogSuggestionStatus.PENDING)), 2, 10, 21));

        mvc.perform(get("/admin/wine-catalog-suggestions").param("page", "2").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(21))
                .andExpect(jsonPath("$.content[0].id").value(SUGGESTION.toString()))
                .andExpect(jsonPath("$.content[0].wineName").value("Gran Reserva"))
                .andExpect(jsonPath("$.content[0].wineryName").value("Famiglia Furfaro"))
                .andExpect(jsonPath("$.content[0].field").value("REGION"))
                .andExpect(jsonPath("$.content[0].proposedValue").value("Mendoza"))
                .andExpect(jsonPath("$.content[0].proposedValues[0]").value("Mendoza"))
                .andExpect(jsonPath("$.content[0].confidence").value("HIGH"))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.content[0].catalogMatch.id").value(MENDOZA.toString()))
                .andExpect(jsonPath("$.content[0].catalogMatch.name").value("Mendoza"))
                .andExpect(jsonPath("$.content[0].sources[0].url").value("https://www.furfaro.com.ar/gran-reserva"))
                .andExpect(jsonPath("$.content[0].sources[0].title").value("Gran Reserva"))
                .andExpect(jsonPath("$.content[0].proposedComposition").isEmpty())
                .andExpect(jsonPath("$.content[0].proposedAltitude").isEmpty());
    }

    @Test
    void approvesWithAnOptionalCatalogChoice() throws Exception {
        when(reviewUseCase.execute(any())).thenReturn(response(WineCatalogSuggestionStatus.APPROVED));

        mvc.perform(post("/admin/wine-catalog-suggestions/{id}/approve", SUGGESTION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(post("/admin/wine-catalog-suggestions/{id}/approve", SUGGESTION)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"catalogId\":\"" + MENDOZA + "\"}"))
                .andExpect(status().isOk());

        var commands = ArgumentCaptor.forClass(ReviewWineCatalogSuggestionCommand.class);
        verify(reviewUseCase, times(2)).execute(commands.capture());
        assertThat(commands.getAllValues()).containsExactly(
                new ReviewWineCatalogSuggestionCommand(SUGGESTION, REVIEWER, Decision.APPROVE, null),
                new ReviewWineCatalogSuggestionCommand(SUGGESTION, REVIEWER, Decision.APPROVE, MENDOZA));
    }

    @Test
    void rejects() throws Exception {
        when(reviewUseCase.execute(any())).thenReturn(response(WineCatalogSuggestionStatus.REJECTED));

        mvc.perform(post("/admin/wine-catalog-suggestions/{id}/reject", SUGGESTION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        verify(reviewUseCase).execute(new ReviewWineCatalogSuggestionCommand(SUGGESTION, REVIEWER, Decision.REJECT, null));
    }

    @Test
    void anUnresolvedApprovalIsUnprocessable() throws Exception {
        when(reviewUseCase.execute(any())).thenThrow(new BusinessRuleViolationException(
                "CATALOG_SUGGESTION_UNRESOLVED", "choose one"));

        mvc.perform(post("/admin/wine-catalog-suggestions/{id}/approve", SUGGESTION))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CATALOG_SUGGESTION_UNRESOLVED"));
    }

    private static WineCatalogSuggestionResponse response(WineCatalogSuggestionStatus status) {
        return new WineCatalogSuggestionResponse(SUGGESTION, UUID.randomUUID(), "Gran Reserva", "Famiglia Furfaro",
                WineCatalogSuggestionField.REGION, "Mendoza", List.of("Mendoza"), null, null,
                List.of(new Source("https://www.furfaro.com.ar/gran-reserva", "Gran Reserva")),
                WineCatalogSuggestionConfidence.HIGH, status, new CatalogMatch(MENDOZA, "Mendoza"),
                Instant.parse("2026-11-17T21:00:00Z"), null);
    }

    private static HandlerMethodArgumentResolver principalResolver() {
        return new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                          NativeWebRequest request, WebDataBinderFactory binderFactory) {
                return REVIEWER.toString();
            }
        };
    }
}
