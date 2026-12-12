package com.vinnot.event.infrastructure.web.request;

import com.vinnot.event.domain.valueobject.EventCancellationReason;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CancelEventRequestTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void aMissingBodyOrReasonUsesThePreselectedReason() {
        assertThat(CancelEventRequest.toCancellation(null).reason()).isEqualTo(EventCancellationReason.UNFORESEEN_CIRCUMSTANCES);
        assertThat(CancelEventRequest.toCancellation(new CancelEventRequest(null, null, null)).reason())
                .isEqualTo(EventCancellationReason.UNFORESEEN_CIRCUMSTANCES);
    }

    @Test
    void theChosenReasonAndNoteReachTheCommand() {
        var cancellation = CancelEventRequest.toCancellation(new CancelEventRequest(null, "OTHER", " Obra en el salón "));
        assertThat(cancellation.reason()).isEqualTo(EventCancellationReason.OTHER);
        assertThat(cancellation.note()).isEqualTo("Obra en el salón");
    }

    @Test
    void reasonCodeIsAcceptedLikeEveryOtherReasonInputAndWinsOverTheLegacyKey() {
        var request = new CancelEventRequest("WEATHER", "OTHER", null);

        assertThat(validator.validate(request)).isEmpty();
        assertThat(CancelEventRequest.toCancellation(request).reason()).isEqualTo(EventCancellationReason.WEATHER);
        assertThat(CancelEventRequest.toCancellation(new CancelEventRequest(" venue_unavailable ", null, null)).reason())
                .isEqualTo(EventCancellationReason.VENUE_UNAVAILABLE);
    }

    @Test
    void anUnknownReasonNamesTheFieldThatCarriedIt() {
        assertThat(validator.validate(new CancelEventRequest("STORM", null, null)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("reasonCode");
        assertThat(validator.validate(new CancelEventRequest(null, "STORM", null)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("reason");
        assertThat(validator.validate(new CancelEventRequest("STORM", null, null)))
                .extracting(ConstraintViolation::getMessage)
                .singleElement().asString()
                .contains("UNFORESEEN_CIRCUMSTANCES").contains("OTHER");
    }

    @Test
    void aNoteLongerThanTheLimitIsStillRejected() {
        assertThat(validator.validate(new CancelEventRequest("OTHER", null, "x".repeat(281))))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("note");
    }
}
