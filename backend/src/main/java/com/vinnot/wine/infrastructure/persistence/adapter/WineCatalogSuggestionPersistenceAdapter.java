package com.vinnot.wine.infrastructure.persistence.adapter;

import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionRepositoryPort;
import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.wine.infrastructure.persistence.entity.WineCatalogSuggestionJpaEntity;
import com.vinnot.wine.infrastructure.persistence.jpa.WineCatalogSuggestionJpaRepository;
import com.vinnot.wine.infrastructure.persistence.jpa.WineCatalogSuggestionJpaRepository.SuggestionRow;
import com.vinnot.wine.infrastructure.persistence.mapper.GrapeCompositionJson;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Stores catalog suggestions with their verified sources and reads them with their wine for reviewers. */
@Component
@RequiredArgsConstructor
public class WineCatalogSuggestionPersistenceAdapter
        implements WineCatalogSuggestionRepositoryPort, WineCatalogSuggestionQueryPort {

    private static final String URL = "url";
    private static final String TITLE = "title";

    /** Writes the JSON array parameters of the insert: plain strings, numbers and nulls only. */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final WineCatalogSuggestionJpaRepository repository;

    @Override
    @Transactional
    public boolean savePendingIfAbsent(WineCatalogSuggestion suggestion) {
        List<Map<String, Object>> composition = GrapeCompositionJson.toRows(suggestion.getComposition());
        VineyardAltitude altitude = suggestion.getAltitude();
        return repository.insertPendingIfAbsent(suggestion.getId(), suggestion.getWineId(),
                suggestion.getField().name(), suggestion.getProposedValue(),
                Objects.nonNull(composition) ? JSON.writeValueAsString(composition) : null,
                Objects.nonNull(altitude) ? altitude.minMeters() : null,
                Objects.nonNull(altitude) ? altitude.maxMeters() : null,
                JSON.writeValueAsString(sourceRows(suggestion.getSources())),
                Objects.nonNull(suggestion.getConfidence()) ? suggestion.getConfidence().name() : null,
                suggestion.getCreatedAt()) > 0;
    }

    @Override
    public WineCatalogSuggestion save(WineCatalogSuggestion suggestion) {
        return toDomain(repository.save(toEntity(suggestion)));
    }

    @Override
    public Optional<WineCatalogSuggestion> findByIdForUpdate(UUID id) {
        return repository.findByIdForUpdate(id).map(WineCatalogSuggestionPersistenceAdapter::toDomain);
    }

    @Override
    public Set<WineCatalogSuggestionField> findPendingOrRejectedFields(UUID wineId) {
        Set<WineCatalogSuggestionField> fields = EnumSet.noneOf(WineCatalogSuggestionField.class);
        repository.findByWineIdAndStatusIn(wineId,
                        List.of(WineCatalogSuggestionStatus.PENDING, WineCatalogSuggestionStatus.REJECTED))
                .forEach(entity -> fields.add(entity.getField()));
        return fields;
    }

    @Override
    public PageResult<SuggestionView> findPending(PageQuery pageQuery) {
        Page<SuggestionRow> page = repository.findViewsByStatus(WineCatalogSuggestionStatus.PENDING,
                PageRequest.of(pageQuery.page(), pageQuery.size()));
        return PageResult.of(page.getContent().stream().map(WineCatalogSuggestionPersistenceAdapter::toView).toList(),
                pageQuery.page(), pageQuery.size(), page.getTotalElements());
    }

    @Override
    public Optional<SuggestionView> findById(UUID id) {
        return repository.findView(id).map(WineCatalogSuggestionPersistenceAdapter::toView);
    }

    private static SuggestionView toView(SuggestionRow row) {
        WineCatalogSuggestion suggestion = toDomain(row.getSuggestion());
        return new SuggestionView(suggestion.getId(), suggestion.getWineId(), row.getWineName(), row.getWineryName(),
                row.getCountryId(), suggestion.getField(), suggestion.getProposedValue(), suggestion.getComposition(),
                suggestion.getAltitude(), suggestion.getSources(), suggestion.getConfidence(), suggestion.getStatus(),
                suggestion.getCreatedAt(), suggestion.getReviewedAt());
    }

    private static WineCatalogSuggestion toDomain(WineCatalogSuggestionJpaEntity entity) {
        return WineCatalogSuggestion.restore(entity.getId(), entity.getWineId(), entity.getField(),
                entity.getProposedValue(), GrapeCompositionJson.fromRows(entity.getProposedComposition()),
                VineyardAltitude.ofNullable(entity.getProposedAltitudeMinMeters(),
                        entity.getProposedAltitudeMaxMeters()),
                sources(entity.getSources()), entity.getConfidence(), entity.getStatus(), entity.getCreatedAt(),
                entity.getReviewedBy(), entity.getReviewedAt());
    }

    private static List<WineCatalogSuggestionSource> sources(List<Map<String, Object>> rows) {
        return Objects.requireNonNullElse(rows, List.<Map<String, Object>>of()).stream()
                .map(row -> new WineCatalogSuggestionSource(Objects.toString(row.get(URL), null),
                        Objects.toString(row.get(TITLE), null)))
                .toList();
    }

    private static List<Map<String, Object>> sourceRows(List<WineCatalogSuggestionSource> sources) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (WineCatalogSuggestionSource source : sources) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put(URL, source.url());
            row.put(TITLE, source.title());
            rows.add(row);
        }
        return rows;
    }

    private static WineCatalogSuggestionJpaEntity toEntity(WineCatalogSuggestion suggestion) {
        WineCatalogSuggestionJpaEntity entity = new WineCatalogSuggestionJpaEntity();
        entity.setId(suggestion.getId());
        entity.setWineId(suggestion.getWineId());
        entity.setField(suggestion.getField());
        entity.setProposedValue(suggestion.getProposedValue());
        entity.setProposedComposition(GrapeCompositionJson.toRows(suggestion.getComposition()));
        if (Objects.nonNull(suggestion.getAltitude())) {
            entity.setProposedAltitudeMinMeters(suggestion.getAltitude().minMeters());
            entity.setProposedAltitudeMaxMeters(suggestion.getAltitude().maxMeters());
        }
        entity.setSources(sourceRows(suggestion.getSources()));
        entity.setConfidence(suggestion.getConfidence());
        entity.setStatus(suggestion.getStatus());
        entity.setCreatedAt(suggestion.getCreatedAt());
        entity.setReviewedBy(suggestion.getReviewedBy());
        entity.setReviewedAt(suggestion.getReviewedAt());
        return entity;
    }
}
