package com.vinnot.admin.infrastructure.web.request;

import com.vinnot.event.domain.valueobject.EventCancellation;
import com.vinnot.event.domain.valueobject.EventCancellationReason;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** #556 re-audit: the admin cancellation body keeps the cancellation contract with a request of its own module. */
class CancelEventAdminRequestTest {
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
        assertThat(CancelEventAdminRequest.toCancellation(null)).isEqualTo(EventCancellation.unspecified());
        assertThat(CancelEventAdminRequest.toCancellation(new CancelEventAdminRequest(null, null, null)))
                .isEqualTo(EventCancellation.unspecified());
    }

    @Test
    void reasonCodeWinsOverTheLegacyKeyIgnoringCaseAndSpaces() {
        var request = new CancelEventAdminRequest(" venue_unavailable ", "OTHER", null);

        assertThat(validator.validate(request)).isEmpty();
        assertThat(CancelEventAdminRequest.toCancellation(request).reason())
                .isEqualTo(EventCancellationReason.VENUE_UNAVAILABLE);
        assertThat(CancelEventAdminRequest.toCancellation(new CancelEventAdminRequest(null, "other", " Obra ")))
                .isEqualTo(new EventCancellation(EventCancellationReason.OTHER, "Obra"));
    }

    @Test
    void anUnknownReasonNamesTheFieldThatCarriedItAndListsTheCodes() {
        assertThat(validator.validate(new CancelEventAdminRequest("STORM", null, null)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("reasonCode");
        assertThat(validator.validate(new CancelEventAdminRequest(null, "STORM", null)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("reason");
        assertThat(validator.validate(new CancelEventAdminRequest("STORM", null, null)))
                .extracting(ConstraintViolation::getMessage)
                .singleElement().asString()
                .contains("UNFORESEEN_CIRCUMSTANCES").contains("OTHER");
    }

    @Test
    void aNoteLongerThanTheLimitIsRejected() {
        assertThat(validator.validate(new CancelEventAdminRequest("OTHER", null,
                "x".repeat(EventCancellation.MAXIMUM_NOTE_LENGTH + 1))))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("note");
    }
}
