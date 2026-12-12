package com.vinnot.wine.application.port.out;

import com.vinnot.wine.domain.model.WineCatalogSuggestionField;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Asks a researcher with web search for a wine's missing catalog values and the pages that state them (#568). Its
 * answers are unverified: the caller fetches every source itself before storing anything. Suggestions are best
 * effort: implementations never throw.
 */
public interface WineCatalogSuggestionProviderPort {

    /**
     * The researcher's proposals; an empty list when it answered without a usable value, and an empty optional when
     * it gave no answer at all (unavailable, busy, failed or unreadable), so the lookup can be tried again later.
     */
    Optional<List<Proposal>> propose(Request request);

    /**
     * What the catalog knows about the wine, and the fields to look up; known values may be blank. {@code imageUrl}
     * is the wine's label image, read by the researcher when Vinnot hosts it.
     */
    record Request(String wineName, String wineryName, String wineType, Integer vintage, String country,
                   String region, List<String> grapes, String imageUrl, Set<WineCatalogSuggestionField> missing) {
    }

    /**
     * One proposed value with the pages the researcher says state it. {@code values} holds the region or country
     * name; {@code grapes} each grape with its share when the researcher found it; {@code altitudeMinMeters} and
     * {@code altitudeMaxMeters} the vineyard altitude range (equal for a single altitude). {@code labelSaysBlend} is
     * true when the label read from the image calls the wine a blend.
     */
    record Proposal(WineCatalogSuggestionField field, List<String> values, List<ProposedGrape> grapes,
                    Integer altitudeMinMeters, Integer altitudeMaxMeters, List<String> sourceUrls,
                    boolean labelSaysBlend) {
    }

    /** A proposed grape and its share in percent, or a null share when the researcher found none. */
    record ProposedGrape(String name, Integer percent) {
    }
}
