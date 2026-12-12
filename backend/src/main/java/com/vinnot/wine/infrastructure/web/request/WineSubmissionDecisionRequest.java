package com.vinnot.wine.infrastructure.web.request;

import com.vinnot.wine.domain.model.WineSubmissionDecision;
import com.vinnot.wine.domain.model.WineSubmissionReviewReason;
import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import com.vinnot.wine.infrastructure.web.validation.WineSubmissionDecisionReason;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A moderator's decision. {@code reasonCode} is a preset that explains the decision and {@code note} the optional free
 * text kept only with {@code OTHER}. {@code reason} is the earlier free-text field, still read when {@code reasonCode}
 * is missing: a code it names, or the es/en label current clients send for a preset, is used as that code when it
 * explains the decision; any other text is kept as the note of {@code OTHER}.
 */
@Getter
@Setter
@NoArgsConstructor
@WineSubmissionDecisionReason
public class WineSubmissionDecisionRequest {

    @NotNull
    private WineSubmissionDecision decision;

    @Size(max = 40)
    private String reasonCode;

    @Size(max = WineSubmissionReviewReason.MAXIMUM_NOTE_LENGTH)
    private String note;

    @Size(max = WineSubmissionReviewReason.MAXIMUM_NOTE_LENGTH)
    private String reason;

    private UUID targetWineId;

    @Size(max = 255)
    private String wineName;

    @Size(max = 255)
    private String wineryName;

    @Size(max = 50)
    private String wineType;

    @Min(1800)
    @Max(Year.MAX_VALUE)
    private Integer vintage;

    @Size(max = 10)
    private List<@Size(max = 100) String> grapes = new ArrayList<>();

    @Size(max = 100)
    private String country;

    @Size(max = 100)
    private String region;

    @DecimalMin("0.0")
    @DecimalMax("100.0")
    private BigDecimal alcoholContent;

    /** The reason the command carries, once validation accepted the request. */
    public WineSubmissionReviewReason toReviewReason() {
        if (Objects.nonNull(reasonCode) && !reasonCode.isBlank()) {
            return new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.fromCode(reasonCode), note);
        }
        Optional<WineSubmissionReviewReasonCode> legacyCode = WineSubmissionReviewReasonCode.isKnown(reason)
                ? Optional.of(WineSubmissionReviewReasonCode.fromCode(reason))
                : LegacyDecisionReasonLabels.codeFor(reason);
        return legacyCode.filter(code -> Objects.isNull(decision) || code.explains(decision))
                .map(code -> new WineSubmissionReviewReason(code, note))
                .orElseGet(() -> WineSubmissionReviewReason.other(reason));
    }
}
