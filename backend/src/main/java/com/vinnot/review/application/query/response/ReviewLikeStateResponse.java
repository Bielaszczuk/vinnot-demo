package com.vinnot.review.application.query.response;

/**
 * Whether the requesting person likes a review after a like or unlike, and the review's likes count.
 *
 * @param liked      whether the person likes the review now
 * @param likesCount the review's likes count now
 */
public record ReviewLikeStateResponse(boolean liked, int likesCount) {
}
