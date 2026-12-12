package com.vinnot.wine.infrastructure.web.controller;

import com.vinnot.shared.infrastructure.web.GlobalExceptionHandler;
import com.vinnot.wine.application.command.model.ReviewWineSubmissionCommand;
import com.vinnot.wine.application.port.in.GetWineSubmissionImageUseCase;
import com.vinnot.wine.application.port.in.GetWineSubmissionUseCase;
import com.vinnot.wine.application.port.in.ReviewWineSubmissionUseCase;
import com.vinnot.wine.application.port.in.SearchWineSubmissionsUseCase;
import com.vinnot.wine.application.query.model.GetWineSubmissionQuery;
import com.vinnot.wine.application.query.model.SearchWineSubmissionsQuery;
import com.vinnot.wine.application.query.response.WineSubmissionResponse;
import com.vinnot.wine.domain.model.WineSubmissionReviewReason;
import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import com.vinnot.wine.domain.model.WineSubmissionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The decision endpoint's reason contract: preset codes, the optional note of OTHER and the earlier free text. */
class WineSubmissionAdminControllerTest {
    private static final UUID MODERATOR = UUID.randomUUID();
    private static final UUID SUBMISSION = UUID.randomUUID();

    private final ReviewWineSubmissionUseCase reviewUseCase = mock(ReviewWineSubmissionUseCase.class);
    private final SearchWineSubmissionsUseCase searchUseCase = mock(SearchWineSubmissionsUseCase.class);
    private final GetWineSubmissionUseCase getUseCase = mock(GetWineSubmissionUseCase.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(reviewUseCase.execute(any())).thenReturn(new WineSubmissionResponse(
                SUBMISSION, WineSubmissionStatus.REJECTED, "La propuesta fue rechazada", null));
        mvc = MockMvcBuilders.standaloneSetup(new WineSubmissionAdminController(
                        searchUseCase, getUseCase,
                        mock(GetWineSubmissionImageUseCase.class), reviewUseCase))
                .setCustomArgumentResolvers(principalResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void aPresetCodeReachesTheCommandIgnoringCaseAndSpacesWithoutTheNote() throws Exception {
        decide("{\"decision\":\"REJECT\",\"reasonCode\":\" not_a_wine \",\"note\":\"ignored\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        assertThat(sentReason()).isEqualTo(new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.NOT_A_WINE, null));
    }

    @Test
    void otherKeepsTheTrimmedNote() throws Exception {
        decide("{\"decision\":\"REQUEST_CORRECTIONS\",\"reasonCode\":\"OTHER\",\"note\":\"  Falta la añada \"}")
                .andExpect(status().isOk());

        assertThat(sentReason()).isEqualTo(WineSubmissionReviewReason.other("Falta la añada"));
    }

    @Test
    void theTranslatedPresetLabelCurrentClientsSendIsReadAsItsCode() throws Exception {
        decide("{\"decision\":\"REJECT\",\"reason\":\"La foto no corresponde a un vino\"}").andExpect(status().isOk());

        assertThat(sentReason()).isEqualTo(new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.NOT_A_WINE, null));
    }

    @Test
    void anEnglishPresetLabelMatchesIgnoringCaseAndSurroundingSpaces() throws Exception {
        decide("{\"decision\":\"REQUEST_CORRECTIONS\",\"reason\":\"  some WINE details are missing \"}")
                .andExpect(status().isOk());

        assertThat(sentReason()).isEqualTo(
                new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.MISSING_DETAILS, null));
    }

    @Test
    void theEarlierFreeTextReasonIsStillReadAsTheNoteOfOther() throws Exception {
        decide("{\"decision\":\"REJECT\",\"reason\":\"Es un vermut, no un vino\"}").andExpect(status().isOk());

        assertThat(sentReason()).isEqualTo(WineSubmissionReviewReason.other("Es un vermut, no un vino"));
    }

    @Test
    void aPresetLabelOfAnotherDecisionStaysTheNoteOfOther() throws Exception {
        decide("{\"decision\":\"REJECT\",\"reason\":\"Faltan datos del vino\"}").andExpect(status().isOk());

        assertThat(sentReason()).isEqualTo(WineSubmissionReviewReason.other("Faltan datos del vino"));
    }

    @Test
    void listsAndDetailsTakeTheReaderLanguageFromAcceptLanguageAndDefaultToSpanish() throws Exception {
        mvc.perform(get("/admin/wine-submissions").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US,en;q=0.9,es;q=0.8"))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/wine-submissions/{id}", SUBMISSION).header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/wine-submissions")).andExpect(status().isOk());
        mvc.perform(get("/admin/wine-submissions/{id}", SUBMISSION).header(HttpHeaders.ACCEPT_LANGUAGE, "fr-FR"))
                .andExpect(status().isOk());

        var searches = ArgumentCaptor.forClass(SearchWineSubmissionsQuery.class);
        verify(searchUseCase, times(2)).execute(searches.capture());
        assertThat(searches.getAllValues()).extracting(SearchWineSubmissionsQuery::language).containsExactly("en", "es");
        var details = ArgumentCaptor.forClass(GetWineSubmissionQuery.class);
        verify(getUseCase, times(2)).execute(details.capture());
        assertThat(details.getAllValues()).extracting(GetWineSubmissionQuery::language).containsExactly("en", "es");
    }

    @Test
    void theEarlierReasonFieldNamingAPresetIsReadAsTheCode() throws Exception {
        decide("{\"decision\":\"REJECT\",\"reason\":\"inappropriate\"}").andExpect(status().isOk());

        assertThat(sentReason()).isEqualTo(new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.INAPPROPRIATE, null));
    }

    @Test
    void reasonCodeWinsOverTheEarlierReason() throws Exception {
        decide("{\"decision\":\"MERGE_EXISTING\",\"reasonCode\":\"ALREADY_IN_CATALOG\",\"reason\":\"Texto viejo\"}")
                .andExpect(status().isOk());

        assertThat(sentReason().code()).isEqualTo(WineSubmissionReviewReasonCode.ALREADY_IN_CATALOG);
    }

    @Test
    void anUnknownCodeIsRefusedNamingTheFieldAndTheAcceptedCodes() throws Exception {
        expectReasonCodeError("{\"decision\":\"REJECT\",\"reasonCode\":\"STORM\"}", WineSubmissionReviewReasonCode.CODES);
    }

    @Test
    void aCodeForAnotherDecisionIsRefusedListingTheCodesOfThisDecision() throws Exception {
        expectReasonCodeError("{\"decision\":\"APPROVE_NEW\",\"reasonCode\":\"NOT_A_WINE\"}",
                "must be one of VERIFIED_LABEL, NEW_TO_CATALOG, OTHER");
    }

    @Test
    void aDecisionWithoutAnyReasonIsRefusedOnReasonCode() throws Exception {
        expectReasonCodeError("{\"decision\":\"REJECT\",\"reason\":\"  \"}", "must not be blank");
    }

    @Test
    void aNoteLongerThanTheStoredReasonIsRefused() throws Exception {
        decide("{\"decision\":\"REJECT\",\"reasonCode\":\"OTHER\",\"note\":\"" + "x".repeat(501) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("E1001"))
                .andExpect(jsonPath("$.details[0].field").value("note"));
        verify(reviewUseCase, never()).execute(any());
    }

    private void expectReasonCodeError(String body, String message) throws Exception {
        decide(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("E1001"))
                .andExpect(jsonPath("$.details.length()").value(1))
                .andExpect(jsonPath("$.details[0].field").value("reasonCode"))
                .andExpect(jsonPath("$.details[0].message").value(containsString(message)));
        verify(reviewUseCase, never()).execute(any());
    }

    private ResultActions decide(String body) throws Exception {
        return mvc.perform(patch("/admin/wine-submissions/{id}/decision", SUBMISSION)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private WineSubmissionReviewReason sentReason() {
        var command = ArgumentCaptor.forClass(ReviewWineSubmissionCommand.class);
        verify(reviewUseCase).execute(command.capture());
        assertThat(command.getValue().submissionId()).isEqualTo(SUBMISSION);
        assertThat(command.getValue().reviewerId()).isEqualTo(MODERATOR);
        return command.getValue().reason();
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
                return MODERATOR.toString();
            }
        };
    }
}
