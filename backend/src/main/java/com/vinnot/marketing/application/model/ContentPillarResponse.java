package com.vinnot.marketing.application.model;

/**
 * A content pillar as the admin API lists it, with its switches (#510: planned when {@code active}, its pending posts
 * approved by the system when {@code autoApprove}) and its performance over the weighting window.
 * {@code autoApproveGloballyEnabled} (#556) tells whether the auto-approval job runs at all
 * ({@code app.marketing.enabled} and {@code app.marketing.auto-approve.enabled}): while it is false, a pillar's
 * {@code autoApprove} is kept but approves nothing.
 */
public record ContentPillarResponse(String code, String nameEs, String nameEn, int weight, boolean active, boolean autoApprove,
        Performance performance, boolean autoApproveGloballyEnabled) {

    /** A pillar whose auto-approval job does not run. */
    public ContentPillarResponse(String code, String nameEs, String nameEn, int weight, boolean active, boolean autoApprove,
            Performance performance) {
        this(code, nameEs, nameEn, weight, active, autoApprove, performance, false);
    }

    /** Measured posts, summed views and interactions, and the planner's factor (1.0 is neutral). */
    public record Performance(int measuredPosts, long views, long interactions, double factor) { }
}
