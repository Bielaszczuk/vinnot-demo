package com.vinnot.wine.application.query.model;

import java.util.UUID;

/** @param language the reader's language ({@code es} or {@code en}) for reasons shown as text */
public record GetWineSubmissionQuery(
        UUID submissionId, UUID requestingUserId, boolean administrator, String language) {
    public GetWineSubmissionQuery(UUID submissionId, UUID requestingUserId, boolean administrator) {
        this(submissionId, requestingUserId, administrator, "es");
    }
}
