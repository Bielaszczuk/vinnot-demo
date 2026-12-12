package com.vinnot.wine.infrastructure.notification;

import com.vinnot.wine.application.port.out.WineSubmissionReasonCopyPort;
import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;

/**
 * Reads a preset's text from {@code email/submission_<language>.properties} ({@code decisionReason.<CODE>}), the
 * copy the submitter's status email uses, so the API and the email say the same thing. Spanish is the fallback.
 */
@Component
public class EmailCopyWineSubmissionReasonAdapter implements WineSubmissionReasonCopyPort {
    private static final String BUNDLE = "email.submission";
    private static final String PREFIX = "decisionReason.";

    @Override
    public Optional<String> presetText(WineSubmissionReviewReasonCode code, String language) {
        ResourceBundle copy = ResourceBundle.getBundle(BUNDLE, Locale.forLanguageTag("en".equals(language) ? "en" : "es"),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        String key = PREFIX + code.name();
        return copy.containsKey(key) ? Optional.of(copy.getString(key)) : Optional.empty();
    }
}
