package com.vinnot.wine.infrastructure.notification;

import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailCopyWineSubmissionReasonAdapterTest {
    private final EmailCopyWineSubmissionReasonAdapter adapter = new EmailCopyWineSubmissionReasonAdapter();

    @Test
    void readsThePresetTextTheSubmitterEmailUsesInEachLanguage() {
        assertThat(adapter.presetText(WineSubmissionReviewReasonCode.NOT_A_WINE, "es"))
                .contains("La foto no corresponde a un vino.");
        assertThat(adapter.presetText(WineSubmissionReviewReasonCode.NOT_A_WINE, "en"))
                .contains("The photo is not of a wine.");
    }

    @Test
    void everyPresetHasTextInBothLanguagesAndOtherHasNone() {
        for (WineSubmissionReviewReasonCode code : WineSubmissionReviewReasonCode.values()) {
            for (String language : new String[] {"es", "en"}) {
                if (code == WineSubmissionReviewReasonCode.OTHER) {
                    assertThat(adapter.presetText(code, language)).isEmpty();
                } else {
                    assertThat(adapter.presetText(code, language)).isPresent();
                }
            }
        }
    }

    @Test
    void anUnsupportedLanguageFallsBackToSpanish() {
        assertThat(adapter.presetText(WineSubmissionReviewReasonCode.MISSING_DETAILS, "fr"))
                .contains("Faltan datos del vino.");
        assertThat(adapter.presetText(WineSubmissionReviewReasonCode.MISSING_DETAILS, null))
                .contains("Faltan datos del vino.");
    }
}
