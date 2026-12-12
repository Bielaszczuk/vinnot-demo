package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidPostCopyException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * How a content slide is laid out (#556): {@code SPOT} a spot illustration with a short headline and a caption strip,
 * {@code CHART} the same with a {@link MiniChart}, {@code VERSUS} two things side by side (A vs B, myth vs reality). A slide
 * stored before layouts existed has none and keeps the plain title and body card.
 */
public enum SlideLayout {
    SPOT,
    CHART,
    VERSUS;

    /** The layout of a name, ignoring case and surrounding spaces; empty for a blank or unknown name. */
    public static Optional<SlideLayout> find(String name) {
        if (Objects.isNull(name) || name.isBlank()) {
            return Optional.empty();
        }
        String wanted = name.strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(layout -> layout.name().equals(wanted)).findFirst();
    }

    /** The layout of a name, null for a blank one; an unknown name breaks the copy. */
    public static SlideLayout fromName(String name) {
        if (Objects.isNull(name) || name.isBlank()) {
            return null;
        }
        return find(name).orElseThrow(() -> new InvalidPostCopyException("unknown slide layout " + name.strip()));
    }
}
