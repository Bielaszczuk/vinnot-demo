package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidRejectReasonException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Why an administrator rejected a post (#556): one preset code, stored as is and translated where it is shown. Only
 * {@link #OTHER} carries an optional detail of up to 500 characters, never only spaces.
 */
public enum RejectReason {
    /** A fact is wrong or doubtful. */
    FACT_ERROR,
    /** The post is confusing or too technical. */
    CONFUSING,
    /** The tone is not the Vinnot voice. */
    OFF_TONE,
    /** The topic repeats a recent post. */
    REPETITIVE,
    /** The slides or the illustration look wrong. */
    WEAK_VISUALS,
    /** The topic does not suit the day it goes out. */
    WRONG_TIMING,
    /** Something else, optionally explained in the detail. */
    OTHER;

    public static final int DETAIL_MAX = 500;

    /** A rejection's reason: its code and, only for {@link #OTHER}, its optional detail. */
    public record Choice(RejectReason reason, String detail) { }

    /** The reason of a code, ignoring case and surrounding spaces; empty for a blank or unknown code. */
    public static Optional<RejectReason> find(String code) {
        if (Objects.isNull(code) || code.isBlank()) {
            return Optional.empty();
        }
        String wanted = code.strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(reason -> reason.name().equals(wanted)).findFirst();
    }

    /**
     * The reason an administrator gave, or null without one. A known code is kept; a detail comes with {@code OTHER} or
     * without a code (then it is {@code OTHER}). A text that is not a code is what clients before #556 sent, which had
     * no length limit: it is kept as {@code OTHER} with that text as its detail, cut at a word boundary to fit 500
     * characters. A detail sent as such that is made only of spaces, over 500 characters, or next to another code is
     * invalid.
     */
    public static Choice choose(String reason, String detail) {
        if (Objects.nonNull(detail) && !detail.isEmpty() && detail.isBlank()) {
            throw new InvalidRejectReasonException("the detail of a rejection cannot be only spaces");
        }
        String safeDetail = Objects.isNull(detail) || detail.isBlank() ? null : detail.strip();
        Optional<RejectReason> code = find(reason);
        if (code.isEmpty() && Objects.nonNull(reason) && !reason.isBlank()) {
            if (Objects.nonNull(safeDetail)) {
                throw new InvalidRejectReasonException("reason must be one of " + Arrays.toString(values()));
            }
            safeDetail = fitLegacyText(reason.strip());
        }
        RejectReason chosen = code.orElse(Objects.isNull(safeDetail) ? null : OTHER);
        if (Objects.isNull(chosen)) {
            return null;
        }
        if (Objects.nonNull(safeDetail) && chosen != OTHER) {
            throw new InvalidRejectReasonException("only OTHER carries a detail");
        }
        if (Objects.nonNull(safeDetail) && safeDetail.length() > DETAIL_MAX) {
            throw new InvalidRejectReasonException("the detail of a rejection must hold at most " + DETAIL_MAX + " characters");
        }
        return new Choice(chosen, safeDetail);
    }

    /** The text cut after its last whole word within {@link #DETAIL_MAX} characters, or at the limit without one. */
    private static String fitLegacyText(String text) {
        if (text.length() <= DETAIL_MAX) {
            return text;
        }
        int cut = DETAIL_MAX;
        while (cut > 0 && !Character.isWhitespace(text.charAt(cut))) {
            cut--;
        }
        if (cut == 0) {
            cut = Character.isHighSurrogate(text.charAt(DETAIL_MAX - 1)) ? DETAIL_MAX - 1 : DETAIL_MAX;
        }
        return text.substring(0, cut).stripTrailing();
    }
}
