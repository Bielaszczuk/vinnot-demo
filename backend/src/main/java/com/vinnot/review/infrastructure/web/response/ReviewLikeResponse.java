package com.vinnot.review.infrastructure.web.response;

import com.vinnot.review.application.query.response.ReviewLikeStateResponse;

/**
 * Answer to a like or unlike: the acknowledgement message plus the resulting state, so a client whose screen was
 * stale (the like was already given or removed elsewhere) can show the current state without refetching.
 *
 * @param message    a human-readable acknowledgement message
 * @param liked      whether the requesting person likes the review now
 * @param likesCount the review's likes count now
 */
public record ReviewLikeResponse(String message, boolean liked, int likesCount) {

    public static ReviewLikeResponse of(String message, ReviewLikeStateResponse state) {
        return new ReviewLikeResponse(message, state.liked(), state.likesCount());
    }
}
