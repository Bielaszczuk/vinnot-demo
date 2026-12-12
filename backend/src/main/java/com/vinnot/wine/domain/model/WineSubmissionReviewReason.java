package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.DomainException;

import java.util.Objects;

/**
 * A moderator's reason for a decision: a preset code and, only with {@link WineSubmissionReviewReasonCode#OTHER}, an
 * optional note shown as written. A note sent with another preset is not kept.
 */
public record WineSubmissionReviewReason(WineSubmissionReviewReasonCode code, String note) {
    /** Longest note, as the stored review reason allows. */
    public static final int MAXIMUM_NOTE_LENGTH = 500;

    public WineSubmissionReviewReason {
        if (Objects.isNull(code)) {
            throw new DomainException("INVALID_SUBMISSION_REVIEW", "Decision reason is required");
        }
        note = code == WineSubmissionReviewReasonCode.OTHER && Objects.nonNull(note) && !note.isBlank()
                ? note.strip() : null;
        if (Objects.nonNull(note) && note.length() > MAXIMUM_NOTE_LENGTH) {
            throw new DomainException("INVALID_SUBMISSION_REVIEW",
                    "Decision note must be at most " + MAXIMUM_NOTE_LENGTH + " characters");
        }
    }

    /** A free-text reason, filed under {@link WineSubmissionReviewReasonCode#OTHER}. */
    public static WineSubmissionReviewReason other(String note) {
        return new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.OTHER, note);
    }
}
