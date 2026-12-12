package com.vinnot.wine.application.command.handler;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand;
import com.vinnot.wine.application.port.in.ReviewWineCatalogSuggestionUseCase;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionRepositoryPort;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort.CatalogEntry;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort.RegionEntry;
import com.vinnot.wine.application.query.handler.WineCatalogSuggestionResponses;
import com.vinnot.wine.application.query.response.WineCatalogSuggestionResponse;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.service.CatalogText;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Approves or rejects an AI catalog suggestion (#563). Approval applies the value through the wine aggregate, only
 * while the field is still empty: grapes take their catalog spelling and, when the suggestion carries them, each
 * grape's share (#568), replacing a placeholder like "Blend" or "Corte" (#571); an altitude becomes the range of the wine's own vineyards; and a region or country must
 * resolve to an existing catalog entry, either the single entry whose name matches or the one the reviewer picks.
 * Nothing is created in the catalog. The suggestion row is locked first, then the wine, so two reviewers never apply
 * it twice.
 */
@Service
@RequiredArgsConstructor
public class ReviewWineCatalogSuggestionCommandHandler implements ReviewWineCatalogSuggestionUseCase {

    static final String OUTDATED = "CATALOG_SUGGESTION_OUTDATED";
    static final String UNRESOLVED = "CATALOG_SUGGESTION_UNRESOLVED";
    static final String INVALID_CHOICE = "INVALID_CATALOG_SUGGESTION_CHOICE";

    private final WineCatalogSuggestionRepositoryPort suggestions;
    private final WineCatalogSuggestionQueryPort suggestionQuery;
    private final WineRepositoryPort wineRepository;
    private final WineSubmissionCatalogLookupPort catalog;

    @Override
    @Transactional
    public WineCatalogSuggestionResponse execute(ReviewWineCatalogSuggestionCommand command) {
        WineCatalogSuggestion suggestion = suggestions.findByIdForUpdate(command.suggestionId())
                .orElseThrow(() -> new EntityNotFoundException("WineCatalogSuggestion", command.suggestionId()));
        Instant now = Instant.now();
        if (command.decision() == ReviewWineCatalogSuggestionCommand.Decision.REJECT) {
            suggestion.reject(command.reviewerId(), now);
        } else {
            suggestion.approve(command.reviewerId(), now);
            Wine wine = wineRepository.findByIdForUpdate(suggestion.getWineId())
                    .orElseThrow(() -> new EntityNotFoundException("Wine", suggestion.getWineId()));
            UUID matchingCountry = Objects.nonNull(wine.getCountryId()) ? wine.getCountryId()
                    : suggestionQuery.findById(suggestion.getId()).map(view -> view.countryId()).orElse(null);
            wineRepository.save(apply(suggestion, wine, command.catalogId(), matchingCountry));
        }
        suggestions.save(suggestion);
        return suggestionQuery.findById(suggestion.getId())
                .map(view -> WineCatalogSuggestionResponses.from(view, null))
                .orElseThrow(() -> new EntityNotFoundException("WineCatalogSuggestion", suggestion.getId()));
    }

    /**
     * Applies the value to the wine and returns it. {@code matchingCountry} is the wine's country, else its winery's:
     * where a proposed region name is matched. The switch covers every field, so no default branch is needed.
     */
    private Wine apply(WineCatalogSuggestion suggestion, Wine wine, UUID catalogId, UUID matchingCountry) {
        return switch (suggestion.getField()) {
            case GRAPES -> applyGrapes(suggestion, wine, catalogId);
            case COUNTRY -> applyCountry(suggestion, wine, catalogId);
            case REGION -> applyRegion(suggestion, wine, catalogId, matchingCountry);
            case ALTITUDE -> applyAltitude(suggestion, wine, catalogId);
        };
    }

    private Wine applyGrapes(WineCatalogSuggestion suggestion, Wine wine, UUID catalogId) {
        if (Objects.nonNull(catalogId)) {
            throw invalid("Grape suggestions take no catalog choice");
        }
        if (!WineCatalogSuggestion.lacksRealGrapes(wine.getGrapes())) {
            throw outdated("The wine already has grapes");
        }
        // Rows stored before #568 carry only the names; each grape is applied once, in its catalog spelling.
        List<Share> proposed = Objects.nonNull(suggestion.getComposition()) ? suggestion.getComposition().shares()
                : suggestion.proposedValues().stream().map(grape -> new Share(grape, null)).toList();
        Set<String> seen = new HashSet<>();
        wine.updateGrapeComposition(GrapeComposition.of(proposed.stream()
                .map(share -> new Share(catalog.matchGrape(share.grape()).orElse(share.grape()), share.percent()))
                .filter(share -> seen.add(CatalogText.normalize(share.grape()))).toList()));
        return wine;
    }

    private Wine applyAltitude(WineCatalogSuggestion suggestion, Wine wine, UUID catalogId) {
        if (Objects.nonNull(catalogId)) {
            throw invalid("Altitude suggestions take no catalog choice");
        }
        if (Objects.nonNull(wine.getVineyardAltitude())) {
            throw outdated("The wine already has a vineyard altitude");
        }
        wine.updateVineyardAltitude(suggestion.getAltitude());
        return wine;
    }

    private Wine applyCountry(WineCatalogSuggestion suggestion, Wine wine, UUID catalogId) {
        if (Objects.nonNull(wine.getCountryId())) {
            throw outdated("The wine already has a country");
        }
        CatalogEntry country = Objects.nonNull(catalogId)
                ? catalog.findCountry(catalogId).orElseThrow(() -> invalid("The selected country does not exist"))
                : catalog.matchCountry(suggestion.getProposedValue()).orElseThrow(() -> unresolved("country"));
        if (Objects.nonNull(wine.getRegionId()) && catalog.findRegion(wine.getRegionId())
                .filter(region -> !region.countryId().equals(country.id())).isPresent()) {
            throw invalid("The wine's region belongs to another country");
        }
        wine.updateOrigin(country.id(), wine.getRegionId());
        return wine;
    }

    private Wine applyRegion(WineCatalogSuggestion suggestion, Wine wine, UUID catalogId, UUID matchingCountry) {
        if (Objects.nonNull(wine.getRegionId())) {
            throw outdated("The wine already has a region");
        }
        RegionEntry region = Objects.nonNull(catalogId)
                ? catalog.findRegion(catalogId).orElseThrow(() -> invalid("The selected region does not exist"))
                : matchRegion(matchingCountry, suggestion.getProposedValue()).orElseThrow(() -> unresolved("region"));
        if (Objects.nonNull(wine.getCountryId()) && !wine.getCountryId().equals(region.countryId())) {
            throw invalid("The selected region belongs to another country than the wine");
        }
        wine.updateOrigin(region.countryId(), region.id());
        return wine;
    }

    private Optional<RegionEntry> matchRegion(UUID countryId, String name) {
        return Objects.nonNull(countryId) ? catalog.matchRegion(countryId, name) : catalog.matchRegionInAnyCountry(name);
    }

    private static BusinessRuleViolationException outdated(String message) {
        return new BusinessRuleViolationException(OUTDATED, message + "; reject the suggestion instead");
    }

    private static BusinessRuleViolationException unresolved(String what) {
        return new BusinessRuleViolationException(UNRESOLVED,
                "The proposed " + what + " matches no single catalog " + what + "; choose one to approve it");
    }

    private static DomainException invalid(String message) {
        return new DomainException(INVALID_CHOICE, message);
    }
}
