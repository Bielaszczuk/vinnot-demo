package com.vinnot.admin.application.query.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Dashboard counters; {@code totalUsers}, {@code activeUsers} and {@code users} are {@code null} for moderators. */
public record AdminStatsResponse(
        Long totalUsers,
        long totalWines,
        long totalWineries,
        long totalEvents,
        long totalReviews,
        long totalRoutes,
        Long activeUsers,
        long publishedEvents,
        long publishedRoutes
) {
    @JsonProperty("users")
    public Long users() {
        return totalUsers;
    }

    @JsonProperty("wines")
    public long wines() {
        return totalWines;
    }

    @JsonProperty("wineries")
    public long wineries() {
        return totalWineries;
    }

    @JsonProperty("events")
    public long events() {
        return totalEvents;
    }

    @JsonProperty("reviews")
    public long reviews() {
        return totalReviews;
    }

    @JsonProperty("routes")
    public long routes() {
        return totalRoutes;
    }
}

