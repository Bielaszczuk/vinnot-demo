package com.vinnot.review.application.command.handler;

import com.vinnot.review.application.command.model.UnlikeReviewCommand;
import com.vinnot.review.application.port.in.UnlikeReviewUseCase;
import com.vinnot.review.application.port.out.ReviewLikeRepositoryPort;
import com.vinnot.review.application.port.out.ReviewPointsPort;
import com.vinnot.review.application.port.out.ReviewRepositoryPort;
import com.vinnot.review.application.query.response.ReviewLikeStateResponse;
import com.vinnot.review.domain.model.Review;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UnlikeReviewCommandHandler implements UnlikeReviewUseCase {

    private final ReviewRepositoryPort reviewRepository;
    private final ReviewLikeRepositoryPort reviewLikeRepository;
    private final ReviewPointsPort points;

    @Override
    @Transactional
    public ReviewLikeStateResponse execute(UnlikeReviewCommand command) {
        Review review = reviewRepository.findByIdForUpdate(command.reviewId())
                .orElseThrow(() -> new EntityNotFoundException("Review", command.reviewId()));

        // An unlike sent twice (another device, a stale screen) finds no like and leaves the review as it is.
        // Without a like of their own the viewer gets the count only where liking is allowed: a review out of
        // moderation or behind a block answers 404, as a like does. Removing an existing own like stays allowed.
        if (!reviewLikeRepository.existsByReviewIdAndUserId(command.reviewId(), command.userId())) {
            if (reviewRepository.isInteractionBlocked(command.reviewId(), command.userId())) {
                throw new EntityNotFoundException("Review", command.reviewId());
            }
            return new ReviewLikeStateResponse(false, review.getLikesCount());
        }

        reviewLikeRepository.deleteByReviewIdAndUserId(command.reviewId(), command.userId());

        review.decrementLikesCount();
        reviewRepository.save(review);
        points.likeRemoved(review.getUserId(), review.getId(), command.userId());
        return new ReviewLikeStateResponse(false, review.getLikesCount());
    }
}
