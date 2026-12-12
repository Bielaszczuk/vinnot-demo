package com.vinnot.wine.application.command.handler;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand;
import com.vinnot.wine.application.command.model.ReviewWineCatalogSuggestionCommand.Decision;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionQueryPort.SuggestionView;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionRepositoryPort;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort.CatalogEntry;
import com.vinnot.wine.application.port.out.WineSubmissionCatalogLookupPort.RegionEntry;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.wine.domain.valueobject.WineType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewWineCatalogSuggestionCommandHandlerTest {

    private static final UUID REVIEWER = UUID.randomUUID();
    private static final UUID ARGENTINA = UUID.randomUUID();
    private static final UUID CHILE = UUID.randomUUID();
    private static final UUID MENDOZA = UUID.randomUUID();
    private static final List<WineCatalogSuggestionSource> SOURCES =
            List.of(new WineCatalogSuggestionSource("https://www.bodega.com.ar/vino", "Vino"));

    private final WineCatalogSuggestionRepositoryPort suggestions = mock(WineCatalogSuggestionRepositoryPort.class);
    private final WineCatalogSuggestionQueryPort suggestionQuery = mock(WineCatalogSuggestionQueryPort.class);
    private final WineRepositoryPort wines = mock(WineRepositoryPort.class);
    private final WineSubmissionCatalogLookupPort catalog = mock(WineSubmissionCatalogLookupPort.class);
    private ReviewWineCatalogSuggestionCommandHandler handler;
    private Wine wine;

    @BeforeEach
    void setUp() {
        handler = new ReviewWineCatalogSuggestionCommandHandler(suggestions, suggestionQuery, wines, catalog);
        wine = Wine.builder().id(UUID.randomUUID()).name("Gran Reserva").wineType(WineType.RED).build();
        when(wines.findByIdForUpdate(wine.getId())).thenReturn(Optional.of(wine));
        when(catalog.matchGrape(anyString())).thenReturn(Optional.empty());
        when(catalog.matchCountry(anyString())).thenReturn(Optional.empty());
        when(catalog.matchRegion(any(), anyString())).thenReturn(Optional.empty());
        when(catalog.matchRegionInAnyCountry(anyString())).thenReturn(Optional.empty());
        when(suggestions.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void approvingGrapesAppliesThemInCatalogSpellingAndMarksTheSuggestionApproved() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.GRAPES, List.of("malbec", "Bonarda"));
        when(catalog.matchGrape("malbec")).thenReturn(Optional.of("Malbec"));

        var response = handler.execute(approve(suggestion, null));

        assertThat(wine.getGrapes()).containsExactly("Malbec", "Bonarda");
        verify(wines).save(wine);
        assertThat(suggestion.getStatus()).isEqualTo(WineCatalogSuggestionStatus.APPROVED);
        assertThat(suggestion.getReviewedBy()).isEqualTo(REVIEWER);
        verify(suggestions).save(suggestion);
        assertThat(response.id()).isEqualTo(suggestion.getId());
    }

    /** #568 S3: approving a grape suggestion writes each grape's share and the grape list in the same order. */
    @Test
    void approvingGrapesWithSharesWritesTheCompositionAndTheGrapesInCatalogSpelling() {
        WineCatalogSuggestion suggestion = WineCatalogSuggestion.proposeGrapes(wine.getId(), wine.getName(), false,
                GrapeComposition.of(List.of(new Share("pinot noir", 30), new Share("Merlot", 70))), SOURCES,
                Instant.now());
        register(suggestion);
        when(catalog.matchGrape("pinot noir")).thenReturn(Optional.of("Pinot Noir"));

        handler.execute(approve(suggestion, null));

        assertThat(wine.getGrapeComposition().shares()).containsExactly(new Share("Merlot", 70),
                new Share("Pinot Noir", 30));
        assertThat(wine.getGrapes()).containsExactly("Merlot", "Pinot Noir");
        verify(wines).save(wine);
    }

    @Test
    void approvingGrapesStoredWithoutACompositionAppliesTheNamesOnceEach() {
        WineCatalogSuggestion legacy = WineCatalogSuggestion.restore(UUID.randomUUID(), wine.getId(),
                WineCatalogSuggestionField.GRAPES, "malbec, Malbec, Bonarda", null, null, List.of(),
                WineCatalogSuggestionConfidence.HIGH, WineCatalogSuggestionStatus.PENDING, Instant.now(), null, null);
        register(legacy);
        when(catalog.matchGrape("malbec")).thenReturn(Optional.of("Malbec"));

        handler.execute(approve(legacy, null));

        assertThat(wine.getGrapes()).containsExactly("Malbec", "Bonarda");
        assertThat(wine.getGrapeComposition().hasPercentages()).isFalse();
    }

    /** #568 S4: approving an altitude writes the range of the wine's own vineyards, only while it has none. */
    @Test
    void approvingAnAltitudeWritesTheWinesVineyardRangeOnlyWhileItHasNone() {
        WineCatalogSuggestion suggestion = WineCatalogSuggestion.proposeAltitude(wine.getId(),
                VineyardAltitude.of(900, 1700), SOURCES, Instant.now());
        register(suggestion);

        handler.execute(approve(suggestion, null));

        assertThat(wine.getVineyardAltitude()).isEqualTo(VineyardAltitude.of(900, 1700));
        verify(wines).save(wine);

        WineCatalogSuggestion later = WineCatalogSuggestion.proposeAltitude(wine.getId(),
                VineyardAltitude.of(1200, 1200), SOURCES, Instant.now());
        register(later);
        assertCode(() -> handler.execute(approve(later, null)), "CATALOG_SUGGESTION_OUTDATED");
        assertThat(wine.getVineyardAltitude()).isEqualTo(VineyardAltitude.of(900, 1700));
    }

    @Test
    void altitudeSuggestionsTakeNoCatalogChoice() {
        WineCatalogSuggestion suggestion = WineCatalogSuggestion.proposeAltitude(wine.getId(),
                VineyardAltitude.of(900, 900), SOURCES, Instant.now());
        register(suggestion);

        assertCode(() -> handler.execute(approve(suggestion, MENDOZA)), "INVALID_CATALOG_SUGGESTION_CHOICE");
        assertThat(wine.getVineyardAltitude()).isNull();
        verify(wines, never()).save(any());
    }

    @Test
    void approvingARegionSetsItAndItsCountryWhenTheNameMatchesASingleCatalogRegion() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.REGION, List.of("Mendoza"));
        when(catalog.matchRegionInAnyCountry("Mendoza")).thenReturn(Optional.of(new RegionEntry(MENDOZA, "Mendoza", ARGENTINA)));

        handler.execute(approve(suggestion, null));

        assertThat(wine.getRegionId()).isEqualTo(MENDOZA);
        assertThat(wine.getCountryId()).isEqualTo(ARGENTINA);
    }

    @Test
    void aRegionIsMatchedInTheWineryCountryWhenTheWineHasNone() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.REGION, List.of("Mendoza"));
        when(suggestionQuery.findById(suggestion.getId())).thenReturn(Optional.of(view(suggestion, ARGENTINA)));
        when(catalog.matchRegion(ARGENTINA, "Mendoza")).thenReturn(Optional.of(new RegionEntry(MENDOZA, "Mendoza", ARGENTINA)));

        handler.execute(approve(suggestion, null));

        assertThat(wine.getRegionId()).isEqualTo(MENDOZA);
        verify(catalog, never()).matchRegionInAnyCountry(anyString());
    }

    @Test
    void anUnmatchedRegionNeedsAnExplicitCatalogChoiceAndLeavesTheWineUntouched() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.REGION, List.of("Valle Inventado"));

        assertThatThrownBy(() -> handler.execute(approve(suggestion, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("CATALOG_SUGGESTION_UNRESOLVED");
        verify(wines, never()).save(any());
        verify(suggestions, never()).save(any());
        assertThat(wine.getRegionId()).isNull();

        when(catalog.findRegion(MENDOZA)).thenReturn(Optional.of(new RegionEntry(MENDOZA, "Mendoza", ARGENTINA)));
        WineCatalogSuggestion retried = stored(WineCatalogSuggestionField.REGION, List.of("Valle Inventado"));
        handler.execute(approve(retried, MENDOZA));
        assertThat(wine.getRegionId()).isEqualTo(MENDOZA);
        assertThat(wine.getCountryId()).isEqualTo(ARGENTINA);
    }

    @Test
    void aChosenRegionOfAnotherCountryThanTheWineIsRefused() {
        wine.updateOrigin(CHILE, null);
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.REGION, List.of("Mendoza"));
        when(catalog.findRegion(MENDOZA)).thenReturn(Optional.of(new RegionEntry(MENDOZA, "Mendoza", ARGENTINA)));

        assertThatThrownBy(() -> handler.execute(approve(suggestion, MENDOZA)))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_CATALOG_SUGGESTION_CHOICE");
        verify(wines, never()).save(any());
    }

    @Test
    void approvingACountrySetsTheMatchedCatalogCountry() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.COUNTRY, List.of("Argentina"));
        when(catalog.matchCountry("Argentina")).thenReturn(Optional.of(new CatalogEntry(ARGENTINA, "Argentina")));

        handler.execute(approve(suggestion, null));

        assertThat(wine.getCountryId()).isEqualTo(ARGENTINA);
    }

    @Test
    void approvingGrapesReplacesAPlaceholderLikeBlendWithTheRealComposition() {
        wine.updateGrapes(List.of("Blend"));
        WineCatalogSuggestion suggestion = WineCatalogSuggestion.proposeGrapes(wine.getId(), wine.getName(), true,
                GrapeComposition.of(List.of(new Share("Merlot", 70), new Share("Pinot Noir", 30))), SOURCES,
                Instant.now());
        register(suggestion);

        handler.execute(approve(suggestion, null));

        assertThat(wine.getGrapeComposition().shares()).containsExactly(new Share("Merlot", 70),
                new Share("Pinot Noir", 30));
        assertThat(wine.getGrapes()).containsExactly("Merlot", "Pinot Noir");
        verify(wines).save(wine);
    }

    @Test
    void neverOverwritesAValueTheWineGainedMeanwhile() {
        wine.updateGrapes(List.of("Syrah"));
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.GRAPES, List.of("Malbec"));

        assertThatThrownBy(() -> handler.execute(approve(suggestion, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("CATALOG_SUGGESTION_OUTDATED");
        assertThat(wine.getGrapes()).containsExactly("Syrah");
        verify(wines, never()).save(any());
    }

    @Test
    void rejectingDiscardsTheSuggestionWithoutTouchingTheWine() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.GRAPES, List.of("Malbec"));

        handler.execute(new ReviewWineCatalogSuggestionCommand(suggestion.getId(), REVIEWER, Decision.REJECT, null));

        assertThat(suggestion.getStatus()).isEqualTo(WineCatalogSuggestionStatus.REJECTED);
        verify(suggestions).save(suggestion);
        verify(wines, never()).findByIdForUpdate(any());
        verify(wines, never()).save(any());
        assertThat(wine.getGrapes()).isEmpty();
    }

    @Test
    void aReviewedSuggestionCannotBeDecidedAgain() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.GRAPES, List.of("Malbec"));
        suggestion.reject(REVIEWER, Instant.now());

        assertThatThrownBy(() -> handler.execute(approve(suggestion, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("CATALOG_SUGGESTION_ALREADY_REVIEWED");
        verify(wines, never()).save(any());
    }

    @Test
    void grapeSuggestionsTakeNoCatalogChoice() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.GRAPES, List.of("Malbec"));

        assertCode(() -> handler.execute(approve(suggestion, MENDOZA)), "INVALID_CATALOG_SUGGESTION_CHOICE");
        assertThat(wine.getGrapes()).isEmpty();
        verify(wines, never()).save(any());
    }

    @Test
    void aCountryOrRegionTheWineGainedMeanwhileIsNotOverwritten() {
        wine.updateOrigin(CHILE, MENDOZA);
        WineCatalogSuggestion country = stored(WineCatalogSuggestionField.COUNTRY, List.of("Argentina"));
        WineCatalogSuggestion region = stored(WineCatalogSuggestionField.REGION, List.of("Maipo"));

        assertCode(() -> handler.execute(approve(country, null)), "CATALOG_SUGGESTION_OUTDATED");
        assertCode(() -> handler.execute(approve(region, null)), "CATALOG_SUGGESTION_OUTDATED");
        assertThat(wine.getCountryId()).isEqualTo(CHILE);
        assertThat(wine.getRegionId()).isEqualTo(MENDOZA);
        verify(wines, never()).save(any());
    }

    @Test
    void approvingACountryWithAnExplicitCatalogChoiceUsesIt() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.COUNTRY, List.of("Argentinien"));
        when(catalog.findCountry(ARGENTINA)).thenReturn(Optional.of(new CatalogEntry(ARGENTINA, "Argentina")));

        handler.execute(approve(suggestion, ARGENTINA));

        assertThat(wine.getCountryId()).isEqualTo(ARGENTINA);
        verify(wines).save(wine);
    }

    @Test
    void anUnknownOrUnmatchedCountryChoiceIsRefused() {
        WineCatalogSuggestion picked = stored(WineCatalogSuggestionField.COUNTRY, List.of("Argentina"));
        when(catalog.findCountry(CHILE)).thenReturn(Optional.empty());
        assertCode(() -> handler.execute(approve(picked, CHILE)), "INVALID_CATALOG_SUGGESTION_CHOICE");

        WineCatalogSuggestion unmatched = stored(WineCatalogSuggestionField.COUNTRY, List.of("Atlantis"));
        assertCode(() -> handler.execute(approve(unmatched, null)), "CATALOG_SUGGESTION_UNRESOLVED");

        WineCatalogSuggestion region = stored(WineCatalogSuggestionField.REGION, List.of("Mendoza"));
        when(catalog.findRegion(MENDOZA)).thenReturn(Optional.empty());
        assertCode(() -> handler.execute(approve(region, MENDOZA)), "INVALID_CATALOG_SUGGESTION_CHOICE");
        assertThat(wine.getCountryId()).isNull();
        verify(wines, never()).save(any());
    }

    @Test
    void aCountryThatContradictsTheWinesRegionIsRefusedAndAMatchingOneKeepsTheRegion() {
        Wine regioned = Wine.builder().id(UUID.randomUUID()).name("Malbec").wineType(WineType.RED)
                .regionId(MENDOZA).build();
        when(wines.findByIdForUpdate(regioned.getId())).thenReturn(Optional.of(regioned));
        when(catalog.findRegion(MENDOZA)).thenReturn(Optional.of(new RegionEntry(MENDOZA, "Mendoza", ARGENTINA)));
        when(catalog.matchCountry("Chile")).thenReturn(Optional.of(new CatalogEntry(CHILE, "Chile")));
        when(catalog.matchCountry("Argentina")).thenReturn(Optional.of(new CatalogEntry(ARGENTINA, "Argentina")));

        assertCode(() -> handler.execute(approve(stored(regioned, WineCatalogSuggestionField.COUNTRY, "Chile"), null)),
                "INVALID_CATALOG_SUGGESTION_CHOICE");
        assertThat(regioned.getCountryId()).isNull();

        handler.execute(approve(stored(regioned, WineCatalogSuggestionField.COUNTRY, "Argentina"), null));
        assertThat(regioned.getCountryId()).isEqualTo(ARGENTINA);
        assertThat(regioned.getRegionId()).isEqualTo(MENDOZA);
    }

    @Test
    void anUnknownSuggestionOrWineIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(suggestions.findByIdForUpdate(unknown)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> handler.execute(new ReviewWineCatalogSuggestionCommand(unknown, REVIEWER,
                Decision.REJECT, null))).isInstanceOf(EntityNotFoundException.class);

        WineCatalogSuggestion orphan = WineCatalogSuggestion.proposeGrapes(UUID.randomUUID(), "Reserva", false,
                GrapeComposition.ofNames(List.of("Malbec")), SOURCES, Instant.now());
        when(suggestions.findByIdForUpdate(orphan.getId())).thenReturn(Optional.of(orphan));
        when(wines.findByIdForUpdate(orphan.getWineId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> handler.execute(approve(orphan, null))).isInstanceOf(EntityNotFoundException.class);
        verify(suggestions, never()).save(any());
    }

    @Test
    void aSuggestionThatVanishesBeforeTheResponseIsReadIsNotFound() {
        WineCatalogSuggestion suggestion = stored(WineCatalogSuggestionField.GRAPES, List.of("Malbec"));
        when(suggestionQuery.findById(suggestion.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.execute(new ReviewWineCatalogSuggestionCommand(suggestion.getId(), REVIEWER,
                Decision.REJECT, null))).isInstanceOf(EntityNotFoundException.class);
    }

    private WineCatalogSuggestion stored(Wine target, WineCatalogSuggestionField field, String value) {
        WineCatalogSuggestion suggestion = WineCatalogSuggestion.proposeName(target.getId(), field, value, SOURCES,
                Instant.now());
        when(suggestions.findByIdForUpdate(suggestion.getId())).thenReturn(Optional.of(suggestion));
        when(suggestionQuery.findById(suggestion.getId())).thenReturn(Optional.of(new SuggestionView(suggestion.getId(),
                target.getId(), target.getName(), null, null, field, value, null, null, SOURCES,
                suggestion.getConfidence(), suggestion.getStatus(), suggestion.getCreatedAt(), null)));
        return suggestion;
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOf(DomainException.class).extracting("code").isEqualTo(code);
    }

    private WineCatalogSuggestion stored(WineCatalogSuggestionField field, List<String> values) {
        WineCatalogSuggestion suggestion = field == WineCatalogSuggestionField.GRAPES
                ? WineCatalogSuggestion.proposeGrapes(wine.getId(), wine.getName(), false,
                        GrapeComposition.ofNames(values), SOURCES, Instant.now())
                : WineCatalogSuggestion.proposeName(wine.getId(), field, values.getFirst(), SOURCES, Instant.now());
        return register(suggestion);
    }

    private WineCatalogSuggestion register(WineCatalogSuggestion suggestion) {
        when(suggestions.findByIdForUpdate(suggestion.getId())).thenReturn(Optional.of(suggestion));
        when(suggestionQuery.findById(eq(suggestion.getId()))).thenAnswer(call -> Optional.of(view(suggestion, null)));
        return suggestion;
    }

    private SuggestionView view(WineCatalogSuggestion suggestion, UUID countryId) {
        return new SuggestionView(suggestion.getId(), wine.getId(), wine.getName(), "Famiglia Furfaro", countryId,
                suggestion.getField(), suggestion.getProposedValue(), suggestion.getComposition(),
                suggestion.getAltitude(), suggestion.getSources(), suggestion.getConfidence(),
                suggestion.getStatus(), suggestion.getCreatedAt(), suggestion.getReviewedAt());
    }

    private static ReviewWineCatalogSuggestionCommand approve(WineCatalogSuggestion suggestion, UUID catalogId) {
        return new ReviewWineCatalogSuggestionCommand(suggestion.getId(), REVIEWER, Decision.APPROVE, catalogId);
    }
}
