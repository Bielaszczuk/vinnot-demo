package com.vinnot.wine.application.command.handler;

import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.wine.application.command.model.SuggestMissingWineCatalogDataCommand;
import com.vinnot.wine.application.port.in.SuggestMissingWineCatalogDataUseCase;
import com.vinnot.wine.application.port.out.CatalogSourcePagePort;
import com.vinnot.wine.application.port.out.CatalogSourcePagePort.SourcePage;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort.Proposal;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort.ProposedGrape;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionRepositoryPort;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort;
import com.vinnot.wine.application.port.out.WineryQueryPort;
import com.vinnot.wine.application.port.out.WineryQueryPort.WineryData;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;
import com.vinnot.wine.domain.service.CatalogSourceEvidence;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Looks up a wine's missing grapes, region, country or vineyard altitude with a web-search researcher and stores each
 * answer as a pending catalog suggestion (#563, #568). A field counts as missing only when neither the wine nor its
 * winery has a value (the altitude: when the wine has none of its own; the grapes: also when they hold a placeholder
 * like "Blend" or "Corte", #571), so a suggestion never competes with a real value. The researcher's answer is never trusted as is: every page it cites is fetched and a value is kept
 * only with the pages that name the wine (or its winery) and state the value; without one such page nothing is
 * stored. Shares of grapes are kept only when a verified page states them, and a wine named or labelled as a blend
 * never gets a single grape. A field is not asked again while it has a pending suggestion, after a reviewer rejected
 * one, or for {@link #UNANSWERED_RETRY_AFTER} after a lookup that produced no verified value for it. That last memory
 * lives in this instance only and is lost on restart; a lookup that got no answer at all is retried on the next
 * generation. The wine itself is never changed here (#124): approval is a reviewer's decision. No transaction spans
 * the researcher call or the page fetches.
 */
@Service
public class SuggestMissingWineCatalogDataCommandHandler implements SuggestMissingWineCatalogDataUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(SuggestMissingWineCatalogDataCommandHandler.class);
    static final int MAX_GRAPES = 5;
    /** Cited pages checked per proposed value, and distinct pages fetched per lookup. */
    static final int MAX_SOURCES_PER_VALUE = 6;
    static final int MAX_PAGES_PER_LOOKUP = 10;
    /** How long a field the lookup found no verified value for is not asked again for that wine. */
    static final Duration UNANSWERED_RETRY_AFTER = Duration.ofDays(7);
    /** Bound of the in-memory record of unanswered fields; the oldest entries are dropped first. */
    static final int MAX_REMEMBERED_UNANSWERED = 10_000;

    private final WineRepositoryPort wineRepository;
    private final WineryQueryPort wineryQuery;
    private final WineCatalogSuggestionRepositoryPort suggestions;
    private final WineCatalogSuggestionProviderPort provider;
    private final WineSubmissionCatalogLookupPort catalog;
    private final CatalogSourcePagePort pages;
    private final Clock clock;
    private final Map<Unanswered, Instant> unanswered = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Unanswered, Instant> eldest) {
                    return size() > MAX_REMEMBERED_UNANSWERED;
                }
            });

    @Autowired
    public SuggestMissingWineCatalogDataCommandHandler(WineRepositoryPort wineRepository, WineryQueryPort wineryQuery,
                                                       WineCatalogSuggestionRepositoryPort suggestions,
                                                       WineCatalogSuggestionProviderPort provider,
                                                       WineSubmissionCatalogLookupPort catalog,
                                                       CatalogSourcePagePort pages) {
        this(wineRepository, wineryQuery, suggestions, provider, catalog, pages, Clock.systemUTC());
    }

    SuggestMissingWineCatalogDataCommandHandler(WineRepositoryPort wineRepository, WineryQueryPort wineryQuery,
                                                WineCatalogSuggestionRepositoryPort suggestions,
                                                WineCatalogSuggestionProviderPort provider,
                                                WineSubmissionCatalogLookupPort catalog, CatalogSourcePagePort pages,
                                                Clock clock) {
        this.wineRepository = wineRepository;
        this.wineryQuery = wineryQuery;
        this.suggestions = suggestions;
        this.provider = provider;
        this.catalog = catalog;
        this.pages = pages;
        this.clock = clock;
    }

    @Override
    public int execute(SuggestMissingWineCatalogDataCommand command) {
        Optional<Wine> found = wineRepository.findById(command.wineId());
        if (found.isEmpty()) {
            return 0;
        }
        Wine wine = found.get();
        WineryData winery = Objects.nonNull(wine.getWineryId())
                ? wineryQuery.findById(wine.getWineryId()).orElse(null) : null;
        String region = firstPresent(wine.getRegionName(), Objects.nonNull(winery) ? winery.regionName() : null);
        String country = firstPresent(wine.getCountryName(), Objects.nonNull(winery) ? winery.countryName() : null);

        Set<WineCatalogSuggestionField> missing = EnumSet.noneOf(WineCatalogSuggestionField.class);
        if (WineCatalogSuggestion.lacksRealGrapes(wine.getGrapes())) {
            missing.add(WineCatalogSuggestionField.GRAPES);
        }
        if (Objects.isNull(wine.getRegionId()) && region.isEmpty()) {
            missing.add(WineCatalogSuggestionField.REGION);
        }
        if (Objects.isNull(wine.getCountryId()) && country.isEmpty()) {
            missing.add(WineCatalogSuggestionField.COUNTRY);
        }
        if (Objects.isNull(wine.getVineyardAltitude())) {
            missing.add(WineCatalogSuggestionField.ALTITUDE);
        }
        missing.removeAll(suggestions.findPendingOrRejectedFields(wine.getId()));
        Instant now = clock.instant();
        missing.removeIf(field -> recentlyUnanswered(wine.getId(), field, now));
        if (missing.isEmpty()) {
            return 0;
        }

        String wineryName = Objects.nonNull(winery) ? winery.name() : null;
        Optional<List<Proposal>> answer = provider.propose(new WineCatalogSuggestionProviderPort.Request(
                wine.getName(), wineryName,
                Objects.nonNull(wine.getWineType()) ? wine.getWineType().name().toLowerCase(Locale.ROOT) : null,
                wine.getVintage(), country, region, WineCatalogSuggestion.realGrapes(wine.getGrapes()),
                wine.getImageUrl(), Set.copyOf(missing)));
        if (Objects.isNull(answer) || answer.isEmpty()) {
            return 0;
        }
        Lookup lookup = new Lookup(wine, wineryName, now);
        int stored = 0;
        for (Proposal proposal : Objects.requireNonNullElse(answer.get(), List.<Proposal>of())) {
            if (Objects.isNull(proposal) || !missing.contains(proposal.field())) {
                continue;
            }
            try {
                Optional<WineCatalogSuggestion> verified = lookup.verify(proposal);
                if (verified.isEmpty()) {
                    continue;
                }
                if (suggestions.savePendingIfAbsent(verified.get())) {
                    stored++;
                }
                missing.remove(proposal.field());
            } catch (DomainException invalid) {
                LOG.info("Discarded an invalid {} suggestion for wine {}: {}", proposal.field(), wine.getId(),
                        invalid.getMessage());
            }
        }
        missing.forEach(field -> unanswered.put(new Unanswered(wine.getId(), field), now));
        return stored;
    }

    private boolean recentlyUnanswered(UUID wineId, WineCatalogSuggestionField field, Instant now) {
        Instant answeredAt = unanswered.get(new Unanswered(wineId, field));
        return Objects.nonNull(answeredAt) && answeredAt.plus(UNANSWERED_RETRY_AFTER).isAfter(now);
    }

    /** A wine field the lookup produced no verified value for. */
    private record Unanswered(UUID wineId, WineCatalogSuggestionField field) {
    }

    /** A fetched page and what its text states. */
    private record ReadPage(SourcePage page, CatalogSourceEvidence evidence) {
    }

    /** A proposed grape in its catalog spelling, with the researcher's own spelling to find it on a page. */
    private record SpelledGrape(String catalogName, String proposedName, Integer percent) {
    }

    /** One wine's lookup: fetches each cited page at most once and checks the proposed values against them. */
    private final class Lookup {

        private final Wine wine;
        private final String wineryName;
        private final Instant now;
        private final Map<String, Optional<ReadPage>> read = new HashMap<>();

        Lookup(Wine wine, String wineryName, Instant now) {
            this.wine = wine;
            this.wineryName = wineryName;
            this.now = now;
        }

        /** The suggestion the verified pages support, or empty when no fetched page states the value. */
        Optional<WineCatalogSuggestion> verify(Proposal proposal) {
            return switch (proposal.field()) {
                case GRAPES -> grapes(proposal);
                case REGION -> name(proposal, firstValue(proposal), firstValue(proposal));
                case COUNTRY -> {
                    String proposed = firstValue(proposal);
                    yield name(proposal, catalog.matchCountry(proposed)
                            .map(WineSubmissionCatalogLookupPort.CatalogEntry::name).orElse(proposed), proposed);
                }
                case ALTITUDE -> altitude(proposal);
            };
        }

        private Optional<WineCatalogSuggestion> grapes(Proposal proposal) {
            List<SpelledGrape> grapes = Objects.requireNonNullElse(proposal.grapes(), List.<ProposedGrape>of())
                    .stream().filter(Objects::nonNull).filter(grape -> Objects.nonNull(grape.name()))
                    .filter(grape -> !grape.name().isBlank()).limit(MAX_GRAPES)
                    .map(grape -> new SpelledGrape(catalog.matchGrape(grape.name()).orElse(grape.name().strip()),
                            grape.name(), grape.percent()))
                    .toList();
            GrapeComposition proposed = GrapeComposition.of(grapes.stream()
                    .map(grape -> new Share(grape.catalogName(), grape.percent())).toList());
            List<ReadPage> supporting = supporting(proposal, evidence -> grapes.stream().allMatch(grape ->
                    evidence.mentions(grape.catalogName()) || evidence.mentions(grape.proposedName())));
            if (supporting.isEmpty()) {
                return Optional.empty();
            }
            GrapeComposition composition = supporting.stream()
                    .anyMatch(page -> page.evidence().statesShares(proposed)) ? proposed : proposed.withoutPercentages();
            return Optional.of(WineCatalogSuggestion.proposeGrapes(wine.getId(), wine.getName(),
                    proposal.labelSaysBlend(), composition, sources(supporting), now));
        }

        private Optional<WineCatalogSuggestion> name(Proposal proposal, String value, String proposed) {
            List<ReadPage> supporting = supporting(proposal,
                    evidence -> evidence.mentions(value) || evidence.mentions(proposed));
            return supporting.isEmpty() ? Optional.empty() : Optional.of(WineCatalogSuggestion.proposeName(
                    wine.getId(), proposal.field(), value, sources(supporting), now));
        }

        private Optional<WineCatalogSuggestion> altitude(Proposal proposal) {
            VineyardAltitude altitude = VineyardAltitude.of(proposal.altitudeMinMeters(), proposal.altitudeMaxMeters());
            List<ReadPage> supporting = supporting(proposal, evidence -> evidence.statesAltitude(altitude));
            return supporting.isEmpty() ? Optional.empty() : Optional.of(WineCatalogSuggestion.proposeAltitude(
                    wine.getId(), altitude, sources(supporting), now));
        }

        /** The cited pages that name the wine or its winery and state the value. */
        private List<ReadPage> supporting(Proposal proposal, Predicate<CatalogSourceEvidence> statesValue) {
            return Objects.requireNonNullElse(proposal.sourceUrls(), List.<String>of()).stream()
                    .filter(Objects::nonNull).map(String::strip).filter(url -> !url.isEmpty()).distinct()
                    .limit(MAX_SOURCES_PER_VALUE)
                    .map(this::read).flatMap(Optional::stream)
                    .filter(page -> page.evidence().mentionsWine(wine.getName(), wineryName))
                    .filter(page -> statesValue.test(page.evidence()))
                    .toList();
        }

        private Optional<ReadPage> read(String url) {
            if (!read.containsKey(url) && read.size() >= MAX_PAGES_PER_LOOKUP) {
                return Optional.empty();
            }
            return read.computeIfAbsent(url, address -> pages.fetch(address)
                    .map(page -> new ReadPage(page, CatalogSourceEvidence.of(page.text()))));
        }

        private List<WineCatalogSuggestionSource> sources(List<ReadPage> supporting) {
            return supporting.stream()
                    .map(page -> new WineCatalogSuggestionSource(page.page().url(), page.page().title())).toList();
        }
    }

    private static String firstValue(Proposal proposal) {
        return Objects.requireNonNullElse(proposal.values(), List.<String>of()).stream().filter(Objects::nonNull)
                .map(String::strip).filter(value -> !value.isEmpty()).findFirst().orElse("");
    }

    private static String firstPresent(String preferred, String fallback) {
        if (Objects.nonNull(preferred) && !preferred.isBlank()) {
            return preferred.strip();
        }
        return Objects.nonNull(fallback) ? fallback.strip() : "";
    }
}
