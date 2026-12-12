package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.wine.domain.service.CatalogText;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * A value the AI proposes for a wine's missing catalog field (#563). It never changes the catalog by itself: an admin
 * or moderator approves it, and only then is the value applied to the wine, or rejects it. Since #568 a suggestion
 * exists only with the web pages Vinnot fetched and found to state the value, and its confidence follows how many
 * sites those pages come from. Grapes are also kept as one comma-separated value, highest share first (grape names
 * never contain commas), next to the composition with each grape's share; an altitude is kept as "900-1700 m".
 */
public final class WineCatalogSuggestion {

    public static final int MAX_VALUE_LENGTH = 300;
    public static final int MAX_SOURCES = 5;
    public static final String UNVERIFIED = "UNVERIFIED_CATALOG_SUGGESTION";
    public static final String BLEND_NEEDS_SEVERAL_GRAPES = "BLEND_NEEDS_SEVERAL_GRAPES";
    static final String ALREADY_REVIEWED = "CATALOG_SUGGESTION_ALREADY_REVIEWED";
    private static final String INVALID = "INVALID_CATALOG_SUGGESTION";
    private static final String GRAPE_SEPARATOR = ", ";
    private static final int BLEND_MIN_GRAPES = 2;
    /** Words that name a wine as a blend of several grapes, compared without case or accents. */
    private static final Set<String> BLEND_WORDS = Set.of("blend", "corte", "assemblage", "ensamblaje", "coupage");

    private final UUID id;
    private final UUID wineId;
    private final WineCatalogSuggestionField field;
    private final String proposedValue;
    private final GrapeComposition composition;
    private final VineyardAltitude altitude;
    private final List<WineCatalogSuggestionSource> sources;
    private final WineCatalogSuggestionConfidence confidence;
    private final Instant createdAt;
    private WineCatalogSuggestionStatus status;
    private UUID reviewedBy;
    private Instant reviewedAt;

    private WineCatalogSuggestion(UUID id, UUID wineId, WineCatalogSuggestionField field, String proposedValue,
                                  GrapeComposition composition, VineyardAltitude altitude,
                                  List<WineCatalogSuggestionSource> sources,
                                  WineCatalogSuggestionConfidence confidence, WineCatalogSuggestionStatus status,
                                  Instant createdAt, UUID reviewedBy, Instant reviewedAt) {
        this.id = Objects.requireNonNull(id, "Suggestion ID cannot be null");
        this.wineId = Objects.requireNonNull(wineId, "Wine ID cannot be null");
        this.field = Objects.requireNonNull(field, "Suggestion field cannot be null");
        this.proposedValue = Objects.requireNonNull(proposedValue, "Proposed value cannot be null");
        this.composition = composition;
        this.altitude = altitude;
        this.sources = List.copyOf(Objects.requireNonNullElse(sources, List.of()));
        this.confidence = confidence;
        this.status = Objects.requireNonNull(status, "Suggestion status cannot be null");
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time cannot be null");
        this.reviewedBy = reviewedBy;
        this.reviewedAt = reviewedAt;
    }

    /**
     * A new pending grape proposal. A wine whose name, or whose label as the researcher read it, says it is a blend
     * needs at least two grapes (#568 S2): a single grape for a blend is discarded.
     */
    public static WineCatalogSuggestion proposeGrapes(UUID wineId, String wineName, boolean labelSaysBlend,
                                                      GrapeComposition composition,
                                                      List<WineCatalogSuggestionSource> sources, Instant now) {
        Objects.requireNonNull(composition, "Grape composition cannot be null");
        if ((labelSaysBlend || isBlendName(wineName)) && composition.size() < BLEND_MIN_GRAPES) {
            throw new DomainException(BLEND_NEEDS_SEVERAL_GRAPES, "A blend needs at least two grapes");
        }
        String value = String.join(GRAPE_SEPARATOR, composition.grapes().stream()
                .map(grape -> grape.replace(",", " ").strip()).toList());
        return pending(wineId, WineCatalogSuggestionField.GRAPES, value, composition, null, sources, now);
    }

    /** A new pending proposal of the altitude range of the wine's own vineyards. */
    public static WineCatalogSuggestion proposeAltitude(UUID wineId, VineyardAltitude altitude,
                                                        List<WineCatalogSuggestionSource> sources, Instant now) {
        Objects.requireNonNull(altitude, "Vineyard altitude cannot be null");
        String value = altitude.minMeters() == altitude.maxMeters() ? altitude.minMeters() + " m"
                : altitude.minMeters() + "-" + altitude.maxMeters() + " m";
        return pending(wineId, WineCatalogSuggestionField.ALTITUDE, value, null, altitude, sources, now);
    }

    /** A new pending region or country name. */
    public static WineCatalogSuggestion proposeName(UUID wineId, WineCatalogSuggestionField field, String value,
                                                    List<WineCatalogSuggestionSource> sources, Instant now) {
        if (field != WineCatalogSuggestionField.REGION && field != WineCatalogSuggestionField.COUNTRY) {
            throw new DomainException(INVALID, "Only a region or a country is proposed by name");
        }
        return pending(wineId, field, Objects.isNull(value) ? "" : value.strip(), null, null, sources, now);
    }

    /** True when the name calls the wine a blend: blend, red blend, white blend, corte, assemblage, ensamblaje... */
    public static boolean isBlendName(String wineName) {
        return Arrays.stream(CatalogText.normalize(wineName).split(" ")).anyMatch(BLEND_WORDS::contains);
    }

    /**
     * True when a wine's grapes are still unknown (#571): the list is empty or holds a placeholder such as "Blend",
     * "Red Blend" or "Corte", which says the wine is a blend without naming the grapes that make it.
     */
    public static boolean lacksRealGrapes(List<String> grapes) {
        return Objects.isNull(grapes) || grapes.isEmpty()
                || grapes.stream().anyMatch(WineCatalogSuggestion::isBlendName);
    }

    /** The grapes of the list that name a grape, without placeholders like "Blend" or "Corte" (#571). */
    public static List<String> realGrapes(List<String> grapes) {
        return Objects.isNull(grapes) ? List.of()
                : grapes.stream().filter(grape -> !isBlendName(grape)).toList();
    }

    private static WineCatalogSuggestion pending(UUID wineId, WineCatalogSuggestionField field, String value,
                                                 GrapeComposition composition, VineyardAltitude altitude,
                                                 List<WineCatalogSuggestionSource> sources, Instant now) {
        if (value.isEmpty() || value.length() > MAX_VALUE_LENGTH) {
            throw new DomainException(INVALID,
                    "A catalog suggestion holds one value of at most " + MAX_VALUE_LENGTH + " characters");
        }
        List<WineCatalogSuggestionSource> verified = distinct(sources);
        if (verified.isEmpty()) {
            throw new DomainException(UNVERIFIED, "A catalog suggestion needs at least one verified source");
        }
        return new WineCatalogSuggestion(UUID.randomUUID(), wineId, field, value, composition, altitude, verified,
                WineCatalogSuggestionConfidence.fromSources(verified), WineCatalogSuggestionStatus.PENDING, now,
                null, null);
    }

    private static List<WineCatalogSuggestionSource> distinct(List<WineCatalogSuggestionSource> sources) {
        Map<String, WineCatalogSuggestionSource> byUrl = new LinkedHashMap<>();
        Objects.requireNonNullElse(sources, List.<WineCatalogSuggestionSource>of()).stream()
                .filter(Objects::nonNull).forEach(source -> byUrl.putIfAbsent(source.url(), source));
        return byUrl.values().stream().limit(MAX_SOURCES).toList();
    }

    /** Rebuilds a stored suggestion; rows stored before #568 have no sources. */
    public static WineCatalogSuggestion restore(UUID id, UUID wineId, WineCatalogSuggestionField field,
                                                String proposedValue, GrapeComposition composition,
                                                VineyardAltitude altitude, List<WineCatalogSuggestionSource> sources,
                                                WineCatalogSuggestionConfidence confidence,
                                                WineCatalogSuggestionStatus status, Instant createdAt,
                                                UUID reviewedBy, Instant reviewedAt) {
        return new WineCatalogSuggestion(id, wineId, field, proposedValue, composition, altitude, sources, confidence,
                status, createdAt, reviewedBy, reviewedAt);
    }

    public void approve(UUID reviewer, Instant now) {
        decide(WineCatalogSuggestionStatus.APPROVED, reviewer, now);
    }

    public void reject(UUID reviewer, Instant now) {
        decide(WineCatalogSuggestionStatus.REJECTED, reviewer, now);
    }

    private void decide(WineCatalogSuggestionStatus decision, UUID reviewer, Instant now) {
        if (status != WineCatalogSuggestionStatus.PENDING) {
            throw new BusinessRuleViolationException(ALREADY_REVIEWED, "This catalog suggestion was already reviewed");
        }
        this.status = decision;
        this.reviewedBy = Objects.requireNonNull(reviewer, "Reviewer cannot be null");
        this.reviewedAt = Objects.requireNonNull(now, "Review time cannot be null");
    }

    /** The proposed values: one per grape, or the single region, country or altitude. */
    public List<String> proposedValues() {
        return values(field, proposedValue);
    }

    /** Splits a stored value into its proposed values: grapes by comma, any other field as one value. */
    public static List<String> values(WineCatalogSuggestionField field, String proposedValue) {
        if (field != WineCatalogSuggestionField.GRAPES) {
            return List.of(proposedValue);
        }
        return Arrays.stream(proposedValue.split(",")).map(String::strip).filter(value -> !value.isEmpty()).toList();
    }

    public UUID getId() { return id; }

    public UUID getWineId() { return wineId; }

    public WineCatalogSuggestionField getField() { return field; }

    public String getProposedValue() { return proposedValue; }

    /** The grapes with their shares (GRAPES only); null for other fields and for rows stored before #568. */
    public GrapeComposition getComposition() { return composition; }

    /** The proposed vineyard altitude range (ALTITUDE only); null for other fields. */
    public VineyardAltitude getAltitude() { return altitude; }

    public List<WineCatalogSuggestionSource> getSources() { return sources; }

    public WineCatalogSuggestionConfidence getConfidence() { return confidence; }

    public WineCatalogSuggestionStatus getStatus() { return status; }

    public Instant getCreatedAt() { return createdAt; }

    public UUID getReviewedBy() { return reviewedBy; }

    public Instant getReviewedAt() { return reviewedAt; }
}
