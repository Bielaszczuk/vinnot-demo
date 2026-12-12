package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.DomainException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Why a moderator decided a wine submission, chosen from presets and stored as a code that each reader sees in their
 * own language. Every preset explains one decision; {@link #OTHER} explains any decision and is the only one that
 * keeps the moderator's free text.
 */
public enum WineSubmissionReviewReasonCode {
    VERIFIED_LABEL(WineSubmissionDecision.APPROVE_NEW),
    NEW_TO_CATALOG(WineSubmissionDecision.APPROVE_NEW),
    ALREADY_IN_CATALOG(WineSubmissionDecision.MERGE_EXISTING),
    SAME_WINE_OTHER_NAME(WineSubmissionDecision.MERGE_EXISTING),
    NOT_A_WINE(WineSubmissionDecision.REJECT),
    DUPLICATE_SUBMISSION(WineSubmissionDecision.REJECT),
    INAPPROPRIATE(WineSubmissionDecision.REJECT),
    LABEL_UNREADABLE(WineSubmissionDecision.REQUEST_CORRECTIONS),
    MISSING_DETAILS(WineSubmissionDecision.REQUEST_CORRECTIONS),
    WRONG_DETAILS(WineSubmissionDecision.REQUEST_CORRECTIONS),
    OTHER(WineSubmissionDecision.values());

    /** Every code, comma separated, for messages that list the accepted values. */
    public static final String CODES = Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));

    private final Set<WineSubmissionDecision> explainedDecisions;

    WineSubmissionReviewReasonCode(WineSubmissionDecision... explainedDecisions) {
        this.explainedDecisions = Set.of(explainedDecisions);
    }

    /** Whether this reason explains the decision. */
    public boolean explains(WineSubmissionDecision decision) {
        return explainedDecisions.contains(decision);
    }

    /** The codes that explain a decision, comma separated, for messages that list the accepted values. */
    public static String codesFor(WineSubmissionDecision decision) {
        return Arrays.stream(values()).filter(code -> code.explains(decision))
                .map(Enum::name).collect(Collectors.joining(", "));
    }

    /** Whether the text names a code, ignoring case and surrounding spaces. */
    public static boolean isKnown(String code) {
        return Objects.nonNull(code) && Arrays.stream(values()).anyMatch(value -> value.name().equals(normalize(code)));
    }

    /** The code a client sent, ignoring case and surrounding spaces. */
    public static WineSubmissionReviewReasonCode fromCode(String code) {
        if (!isKnown(code)) {
            throw new DomainException("INVALID_SUBMISSION_REVIEW", "Unknown decision reason; use one of " + CODES);
        }
        return valueOf(normalize(code));
    }

    private static String normalize(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }
}
