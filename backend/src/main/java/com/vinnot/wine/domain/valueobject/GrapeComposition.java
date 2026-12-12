package com.vinnot.wine.domain.valueobject;

import com.vinnot.shared.domain.base.ValueObject;
import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.wine.domain.service.CatalogText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The grapes of a wine with the share of each one, when known (#568). Shares are whole percentages from 1 to 100 and
 * add up to at most 100; a grape without a known share has none. Grapes are kept from the highest share down, grapes
 * without a share last in their given order, so {@link #grapes()} is the wine's grape list in that same order.
 */
public final class GrapeComposition extends ValueObject {

    public static final String INVALID = "INVALID_GRAPE_COMPOSITION";
    public static final int MAX_GRAPES = 50;
    public static final int MAX_GRAPE_LENGTH = 100;
    private static final int FULL = 100;

    /** One grape and its share in percent, or a null share when unknown. */
    public record Share(String grape, Integer percent) {
    }

    private final List<Share> shares;

    private GrapeComposition(List<Share> shares) {
        this.shares = List.copyOf(shares);
    }

    /** A validated composition; throws {@link #INVALID} when a grape is blank or repeated or a share is out of range. */
    public static GrapeComposition of(List<Share> shares) {
        if (Objects.isNull(shares) || shares.isEmpty() || shares.size() > MAX_GRAPES) {
            throw invalid("A grape composition needs 1 to " + MAX_GRAPES + " grapes");
        }
        List<Share> cleaned = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int total = 0;
        for (Share share : shares) {
            if (Objects.isNull(share) || Objects.isNull(share.grape()) || share.grape().isBlank()
                    || share.grape().strip().length() > MAX_GRAPE_LENGTH) {
                throw invalid("Every grape needs a name of at most " + MAX_GRAPE_LENGTH + " characters");
            }
            if (Objects.nonNull(share.percent()) && (share.percent() < 1 || share.percent() > FULL)) {
                throw invalid("A grape's share is a whole percentage from 1 to 100");
            }
            if (!seen.add(CatalogText.normalize(share.grape()))) {
                throw invalid("A grape appears only once in a composition");
            }
            total += Objects.requireNonNullElse(share.percent(), 0);
            cleaned.add(new Share(share.grape().strip(), share.percent()));
        }
        if (total > FULL) {
            throw invalid("The grape shares add up to more than 100%");
        }
        cleaned.sort(Comparator.comparing(Share::percent, Comparator.nullsLast(Comparator.reverseOrder())));
        return new GrapeComposition(cleaned);
    }

    /** A composition of grape names without shares, in the given order. */
    public static GrapeComposition ofNames(List<String> grapes) {
        return of(Objects.requireNonNullElse(grapes, List.<String>of()).stream()
                .map(grape -> new Share(grape, null)).toList());
    }

    public List<Share> shares() {
        return shares;
    }

    /** The grape names, highest share first. */
    public List<String> grapes() {
        return shares.stream().map(Share::grape).toList();
    }

    public int size() {
        return shares.size();
    }

    /** True when at least one grape has a known share. */
    public boolean hasPercentages() {
        return shares.stream().anyMatch(share -> Objects.nonNull(share.percent()));
    }

    /** The same grapes in the same order, without their shares. */
    public GrapeComposition withoutPercentages() {
        return new GrapeComposition(shares.stream().map(share -> new Share(share.grape(), null)).toList());
    }

    /** "70% Merlot, 30% Pinot Noir": each grape with its share, or its name alone when the share is unknown. */
    public String describe() {
        return shares.stream()
                .map(share -> Objects.nonNull(share.percent()) ? share.percent() + "% " + share.grape() : share.grape())
                .collect(Collectors.joining(", "));
    }

    @Override
    protected Object[] getEqualityComponents() {
        return new Object[]{shares};
    }

    private static DomainException invalid(String message) {
        return new DomainException(INVALID, message);
    }
}
