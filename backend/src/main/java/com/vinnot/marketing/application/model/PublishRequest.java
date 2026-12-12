package com.vinnot.marketing.application.model;

import com.vinnot.marketing.domain.model.SocialNetwork;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One post to publish on one network (#510): the public URLs of its carousel images in order, their alt text and the
 * network's caption. {@code imageAltTexts} (#556 re-audit) holds one alt text per image, describing what it draws; when it
 * is empty every image takes the shared {@code altText}.
 */
public record PublishRequest(UUID postId, SocialNetwork network, List<String> imageUrls,
        String altText, NetworkCaption caption, List<String> imageAltTexts) {
    public PublishRequest {
        Objects.requireNonNull(postId, "postId");
        Objects.requireNonNull(network, "network");
        imageUrls = List.copyOf(Objects.requireNonNull(imageUrls, "imageUrls"));
        Objects.requireNonNull(caption, "caption");
        imageAltTexts = Objects.isNull(imageAltTexts) ? List.of() : List.copyOf(imageAltTexts);
        if (!imageAltTexts.isEmpty() && imageAltTexts.size() != imageUrls.size()) {
            throw new IllegalArgumentException("one alt text per image");
        }
    }

    /** A request whose images all share {@code altText}. */
    public PublishRequest(UUID postId, SocialNetwork network, List<String> imageUrls, String altText, NetworkCaption caption) {
        this(postId, network, imageUrls, altText, caption, List.of());
    }

    /** The alt text of the image at {@code index}: its own one, or the shared one. */
    public String altTextOf(int index) {
        return imageAltTexts.isEmpty() ? altText : imageAltTexts.get(index);
    }
}
