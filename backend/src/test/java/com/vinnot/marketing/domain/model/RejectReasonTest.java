package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidRejectReasonException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** #556 QW5-16: a rejection's reason is a preset code; only OTHER carries an optional detail of up to 500 characters. */
class RejectReasonTest {

    @Test
    void aPresetCodeIsKeptIgnoringCaseAndNoReasonIsNull() {
        assertThat(RejectReason.choose("fact_error", null)).isEqualTo(new RejectReason.Choice(RejectReason.FACT_ERROR, null));
        assertThat(RejectReason.choose(" WEAK_VISUALS ", "")).isEqualTo(new RejectReason.Choice(RejectReason.WEAK_VISUALS, null));
        assertThat(RejectReason.choose(null, null)).isNull();
        assertThat(RejectReason.choose("  ", "")).isNull();
        assertThat(RejectReason.values()).extracting(Enum::name).containsExactly("FACT_ERROR", "CONFUSING", "OFF_TONE", "REPETITIVE",
                "WEAK_VISUALS", "WRONG_TIMING", "OTHER");
    }

    @Test
    void otherCarriesAnOptionalDetailOfUpTo500CharactersNeverOnlySpaces() {
        assertThat(RejectReason.choose("OTHER", " Habla de pizza. ")).isEqualTo(new RejectReason.Choice(RejectReason.OTHER, "Habla de pizza."));
        assertThat(RejectReason.choose("OTHER", null)).isEqualTo(new RejectReason.Choice(RejectReason.OTHER, null));
        assertThat(RejectReason.choose(null, "Sin código")).as("a detail without a code is OTHER")
                .isEqualTo(new RejectReason.Choice(RejectReason.OTHER, "Sin código"));
        assertThat(RejectReason.choose("OTHER", "x".repeat(500)).detail()).hasSize(500);

        assertThatThrownBy(() -> RejectReason.choose("OTHER", "   ")).isInstanceOf(InvalidRejectReasonException.class)
                .hasMessage("the detail of a rejection cannot be only spaces");
        assertThatThrownBy(() -> RejectReason.choose("OTHER", "x".repeat(501))).isInstanceOf(InvalidRejectReasonException.class)
                .hasMessage("the detail of a rejection must hold at most 500 characters");
        assertThatThrownBy(() -> RejectReason.choose("OFF_TONE", "porque sí")).isInstanceOf(InvalidRejectReasonException.class)
                .hasMessage("only OTHER carries a detail");
    }

    @Test
    void aTextThatIsNotACodeIsWhatOlderClientsSendAndBecomesOtherWithThatDetail() {
        assertThat(RejectReason.choose("Muy largo", null)).isEqualTo(new RejectReason.Choice(RejectReason.OTHER, "Muy largo"));
        assertThatThrownBy(() -> RejectReason.choose("Muy largo", "y además")).isInstanceOf(InvalidRejectReasonException.class)
                .hasMessageStartingWith("reason must be one of");
    }

    @Test
    void aLongTextFromAnOlderClientIsKeptAsOtherCutAtAWordBoundaryWithin500Characters() {
        String legacy = "palabra ".repeat(70).strip();

        RejectReason.Choice choice = RejectReason.choose(legacy, null);

        assertThat(choice.reason()).isEqualTo(RejectReason.OTHER);
        assertThat(choice.detail()).hasSize(495).endsWith("palabra").doesNotEndWith(" ");
        assertThat(legacy).startsWith(choice.detail());
    }

    @Test
    void aLongTextFromAnOlderClientWithoutSpacesIsCutAt500Characters() {
        assertThat(RejectReason.choose("x".repeat(600), null)).isEqualTo(new RejectReason.Choice(RejectReason.OTHER, "x".repeat(500)));
        assertThat(RejectReason.choose(" " + "y".repeat(500) + " ", null)).as("surrounding spaces do not count")
                .isEqualTo(new RejectReason.Choice(RejectReason.OTHER, "y".repeat(500)));
    }
}
