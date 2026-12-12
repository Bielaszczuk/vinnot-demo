package com.vinnot.wine.application.port.out;

import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;

import java.util.Optional;

/** Readable text of a moderator's preset reason, in the reader's language. */
public interface WineSubmissionReasonCopyPort {
    /**
     * @param language {@code es} or {@code en}; any other value reads Spanish
     * @return the preset's text, or empty for {@link WineSubmissionReviewReasonCode#OTHER}, which has no text of its own
     */
    Optional<String> presetText(WineSubmissionReviewReasonCode code, String language);
}
