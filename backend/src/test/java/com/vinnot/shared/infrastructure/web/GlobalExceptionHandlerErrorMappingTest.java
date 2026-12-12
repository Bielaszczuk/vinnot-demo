package com.vinnot.shared.infrastructure.web;

import com.vinnot.shared.application.util.DateTimeUtils;
import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerErrorMappingTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MappingController())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void aDateThatCannotBeParsedAnswersBadRequestInvalidDate() throws Exception {
        mvc.perform(get("/mapping/date").param("value", "13/07/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void aUniqueViolationStillAnswersDuplicateEntry() throws Exception {
        mvc.perform(get("/mapping/integrity").param("sqlState", "23505"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ENTRY"));
    }

    @Test
    void anotherIntegrityViolationIsNotReportedAsADuplicate() throws Exception {
        mvc.perform(get("/mapping/integrity").param("sqlState", "23503"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DATA_INTEGRITY_VIOLATION"))
                .andExpect(jsonPath("$.message").value(containsString("related data")));
    }

    @Test
    void anUploadOverTheMultipartLimitAnswersRequestBodyTooLarge() throws Exception {
        mvc.perform(get("/mapping/upload"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("REQUEST_BODY_TOO_LARGE"))
                .andExpect(jsonPath("$.status").value(413));
    }

    @Test
    void anUnknownEnumValueNamesTheFieldAndTheAcceptedValues() throws Exception {
        mvc.perform(post("/mapping/route").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficulty\":\"EASY\",\"stops\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.details[0].field").value("difficulty"))
                .andExpect(jsonPath("$.details[0].message").value("Must be one of: SHORT, MEDIUM, LONG"));
    }

    @Test
    void anUnknownNestedEnumValueNamesItsFullPath() throws Exception {
        mvc.perform(post("/mapping/route").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficulty\":\"SHORT\",\"stops\":[{\"type\":\"CASTLE\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("stops[0].type"))
                .andExpect(jsonPath("$.details[0].message").value("Must be one of: WINERY, RESTAURANT"));
    }

    @Test
    void anInvalidQueryParameterNamesTheParameter() throws Exception {
        mvc.perform(get("/mapping/filter").param("difficulty", "EASY"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.details[0].field").value("difficulty"))
                .andExpect(jsonPath("$.details[0].message").value("Must be one of: SHORT, MEDIUM, LONG"));
    }

    @Test
    void malformedJsonKeepsAnsweringInvalidRequestWithoutDetails() throws Exception {
        mvc.perform(post("/mapping/route").contentType(MediaType.APPLICATION_JSON).content("{\"difficulty\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.details").value(nullValue()));
    }

    @Test
    void aDomainRuleThatNamesItsFieldAndReasonAnswersThemInDetails() throws Exception {
        mvc.perform(get("/mapping/domain").param("detailed", "true"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_THING"))
                .andExpect(jsonPath("$.message").value("thing is wrong"))
                .andExpect(jsonPath("$.details[0].field").value("things[1]"))
                .andExpect(jsonPath("$.details[0].reason").value("THING_REASON"))
                .andExpect(jsonPath("$.details[0].message").value("thing is wrong"));
    }

    @Test
    void aDomainRuleWithoutDetailsKeepsAnsweringWithoutDetails() throws Exception {
        mvc.perform(get("/mapping/domain").param("detailed", "false"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_THING"))
                .andExpect(jsonPath("$.details").value(nullValue()));
    }

    enum Difficulty { SHORT, MEDIUM, LONG }

    enum StopType { WINERY, RESTAURANT }

    record Stop(StopType type) { }

    record RouteRequest(Difficulty difficulty, List<Stop> stops) { }

    @RestController
    static class MappingController {

        @GetMapping("/mapping/date")
        String date(@RequestParam String value) {
            return String.valueOf(DateTimeUtils.parseFlexibleInstant(value));
        }

        @GetMapping("/mapping/integrity")
        String integrity(@RequestParam String sqlState) {
            throw new DataIntegrityViolationException("could not execute statement",
                    new SQLException("constraint violated", sqlState));
        }

        @GetMapping("/mapping/upload")
        String upload() {
            throw new MaxUploadSizeExceededException(10L * 1024 * 1024);
        }

        @PostMapping("/mapping/route")
        String route(@RequestBody RouteRequest request) {
            return request.difficulty().name();
        }

        @GetMapping("/mapping/domain")
        String domain(@RequestParam boolean detailed) {
            throw detailed
                    ? new DomainException("INVALID_THING", "thing is wrong",
                            List.of(Map.of("field", "things[1]", "reason", "THING_REASON", "message", "thing is wrong")))
                    : new DomainException("INVALID_THING", "thing is wrong");
        }

        @GetMapping("/mapping/filter")
        String filter(@RequestParam Difficulty difficulty) {
            return difficulty.name();
        }
    }
}
