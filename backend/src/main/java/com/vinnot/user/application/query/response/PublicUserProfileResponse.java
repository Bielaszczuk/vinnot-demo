package com.vinnot.user.application.query.response;

import com.vinnot.user.application.port.out.SocialProfilePort.SocialProfile;
import com.vinnot.user.application.port.out.SocialProfilePort.TasteSlice;
import com.vinnot.user.application.port.out.SocialProfilePort.TasteTraits;
import com.vinnot.user.domain.model.User;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What any signed-in member sees on another member's profile. The first five fields predate #541; the social fields
 * follow. Email, phone, roles (#556: they would list the staff accounts) and the cellar setting itself are never part
 * of it.
 *
 * @param cellarCount     the cellar size, or {@code null} when the cellar is not visible to the viewer
 * @param affinityPercent taste affinity with the viewer; {@code null} for oneself or when either rated fewer than five
 *                        wines
 * @param tasteWheel      up to eight grapes, eight wine types and eight regions, each with its tone and rated wines;
 *                        {@code null} while the member rated fewer than five wines
 * @param tasteTraits     structure and aroma families of the wines the member liked, overridden per trait by their
 *                        manual values ({@code adjusted}); on the member's own profile only, their taste quiz fills
 *                        missing data ({@code fromQuiz}). {@code null} when there is nothing to show. Other members
 *                        never see anything derived from the quiz (#556).
 */
public record PublicUserProfileResponse(
        UUID id,
        String username,
        String fullName,
        String avatarUrl,
        Instant createdAt,
        String bio,
        String tier,
        long followersCount,
        long followingCount,
        long reviewsCount,
        Long cellarCount,
        boolean cellarVisible,
        boolean following,
        boolean followsYou,
        Integer affinityPercent,
        List<TasteSlice> tasteWheel,
        TasteTraits tasteTraits
) {
    /** @param avatarUrl the profile photo URL clients load, or {@code null} without one */
    public static PublicUserProfileResponse of(User user, String avatarUrl, SocialProfile social) {
        return new PublicUserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                avatarUrl,
                user.getCreatedAt(),
                user.getBio(),
                social.tier(),
                social.followersCount(),
                social.followingCount(),
                social.reviewsCount(),
                social.cellarCount(),
                social.cellarVisible(),
                social.following(),
                social.followsYou(),
                social.affinityPercent(),
                social.tasteWheel(),
                social.tasteTraits());
    }
}
