package com.vinnot.review.application.port.in;

import com.vinnot.review.application.command.model.UnlikeReviewCommand;
import com.vinnot.review.application.query.response.ReviewLikeStateResponse;

public interface UnlikeReviewUseCase {

    /**
     * Removes the like of a review for the requesting person. Idempotent: repeating it leaves the like as it is.
     *
     * @param command the review and the person
     * @return the resulting like state
     */
    ReviewLikeStateResponse execute(UnlikeReviewCommand command);
}
