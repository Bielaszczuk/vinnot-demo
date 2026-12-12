package com.vinnot.wine.infrastructure.persistence.mapper;

import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Stores a grape composition as a JSON array of {"grape": name, "percent": share or null} (#568). */
public final class GrapeCompositionJson {

    static final String GRAPE = "grape";
    static final String PERCENT = "percent";

    private GrapeCompositionJson() {
    }

    /** The JSON rows of a composition, or null when there is none. */
    public static List<Map<String, Object>> toRows(GrapeComposition composition) {
        if (Objects.isNull(composition)) {
            return null;
        }
        return composition.shares().stream().map(share -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put(GRAPE, share.grape());
            row.put(PERCENT, share.percent());
            return row;
        }).toList();
    }

    /** The composition stored in the rows, or null when there are none. */
    public static GrapeComposition fromRows(List<Map<String, Object>> rows) {
        if (Objects.isNull(rows) || rows.isEmpty()) {
            return null;
        }
        return GrapeComposition.of(rows.stream()
                .map(row -> new Share(Objects.toString(row.get(GRAPE), null),
                        row.get(PERCENT) instanceof Number percent ? percent.intValue() : null))
                .toList());
    }
}
