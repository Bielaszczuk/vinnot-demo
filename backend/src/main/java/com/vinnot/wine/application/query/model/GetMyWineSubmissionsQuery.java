package com.vinnot.wine.application.query.model;

import java.util.UUID;

/** @param language the reader's language ({@code es} or {@code en}) for reasons shown as text */
public record GetMyWineSubmissionsQuery(UUID userId, int page, int size, String language) {
    public GetMyWineSubmissionsQuery(UUID userId, int page, int size) {
        this(userId, page, size, "es");
    }
}
