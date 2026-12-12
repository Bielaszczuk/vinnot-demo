package com.vinnot.wine.infrastructure.web.request;

import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The es and en labels the website and the app sent as {@code reason} for each preset before {@code reasonCode}
 * existed, read back as their code (exact text after trimming, ignoring case). V101 converts stored decisions with
 * the same labels. Each code still has to explain the decision it was sent with.
 */
final class LegacyDecisionReasonLabels {
    private static final Map<String, WineSubmissionReviewReasonCode> CODES = Map.ofEntries(
            label("Datos verificados con la etiqueta", WineSubmissionReviewReasonCode.VERIFIED_LABEL),
            label("Details verified against the label", WineSubmissionReviewReasonCode.VERIFIED_LABEL),
            label("Vino nuevo para el catálogo", WineSubmissionReviewReasonCode.NEW_TO_CATALOG),
            label("New wine for the catalog", WineSubmissionReviewReasonCode.NEW_TO_CATALOG),
            label("El vino ya está en el catálogo", WineSubmissionReviewReasonCode.ALREADY_IN_CATALOG),
            label("This wine is already in the catalog", WineSubmissionReviewReasonCode.ALREADY_IN_CATALOG),
            label("Es el mismo vino con otro nombre", WineSubmissionReviewReasonCode.SAME_WINE_OTHER_NAME),
            label("Same wine under a different name", WineSubmissionReviewReasonCode.SAME_WINE_OTHER_NAME),
            label("La foto no corresponde a un vino", WineSubmissionReviewReasonCode.NOT_A_WINE),
            label("The photo is not of a wine", WineSubmissionReviewReasonCode.NOT_A_WINE),
            label("Esta propuesta ya fue enviada", WineSubmissionReviewReasonCode.DUPLICATE_SUBMISSION),
            label("This submission was already sent", WineSubmissionReviewReasonCode.DUPLICATE_SUBMISSION),
            label("Contenido inapropiado", WineSubmissionReviewReasonCode.INAPPROPRIATE),
            label("Inappropriate content", WineSubmissionReviewReasonCode.INAPPROPRIATE),
            label("La foto de la etiqueta no se lee bien", WineSubmissionReviewReasonCode.LABEL_UNREADABLE),
            label("The label photo is hard to read", WineSubmissionReviewReasonCode.LABEL_UNREADABLE),
            label("Faltan datos del vino", WineSubmissionReviewReasonCode.MISSING_DETAILS),
            label("Some wine details are missing", WineSubmissionReviewReasonCode.MISSING_DETAILS),
            label("Algunos datos no coinciden con la etiqueta", WineSubmissionReviewReasonCode.WRONG_DETAILS),
            label("Some details do not match the label", WineSubmissionReviewReasonCode.WRONG_DETAILS));

    private LegacyDecisionReasonLabels() {
    }

    /** The preset a label names, or empty for any other text. */
    static Optional<WineSubmissionReviewReasonCode> codeFor(String label) {
        return Objects.isNull(label) ? Optional.empty() : Optional.ofNullable(CODES.get(normalize(label)));
    }

    private static Map.Entry<String, WineSubmissionReviewReasonCode> label(
            String text, WineSubmissionReviewReasonCode code) {
        return Map.entry(normalize(text), code);
    }

    private static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT);
    }
}
