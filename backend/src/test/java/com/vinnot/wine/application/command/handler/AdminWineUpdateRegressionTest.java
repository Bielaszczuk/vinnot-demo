package com.vinnot.wine.application.command.handler;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.vinnot.wine.application.command.model.UpdateWineCommand;
import com.vinnot.wine.application.command.model.CreateWineCommand;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.valueobject.WineType;
import com.vinnot.wine.domain.valueobject.ServingTemperature;
import com.vinnot.wine.domain.valueobject.PriceRange;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.shared.domain.exception.DomainException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.vinnot.wine.application.service.RecommendWineService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.argThat;

class AdminWineUpdateRegressionTest {
    // Same defaults as the application mapper (spring.jackson.use-jackson2-defaults=true).
    private final ObjectMapper mapper = JsonMapper.builder().configureForJackson2().build();
    private final WineRepositoryPort wines = mock(WineRepositoryPort.class);

    @Test
    void updatingOneScorePreservesCatalogAndTranslations() throws Exception {
        Wine wine = Wine.create("Reserva", UUID.randomUUID(), WineType.RED, UUID.randomUUID());
        wine.updateBasicInfo("Reserva", 2020, "Reserva", "Español");
        wine.replaceDescriptions("Español", "English");
        wine.updateGrapes(List.of("Malbec"));
        wine.updateServingInfo(new BigDecimal("14"), ServingTemperature.of(14, 18),
                PriceRange.of(BigDecimal.ZERO, BigDecimal.TEN));
        wine.updateTasteProfile(40, 60, 70, 10);
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        var command = mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"bodyScore\":0}", UpdateWineCommand.class);

        new UpdateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(command);

        assertThat(wine.getName()).isEqualTo("Reserva");
        assertThat(wine.getVintage()).isEqualTo(2020);
        assertThat(wine.getDescriptionEn()).isEqualTo("English");
        assertThat(wine.getDescriptionEs()).isEqualTo("Español");
        assertThat(wine.getGrapes()).containsExactly("Malbec");
        assertThat(wine.getServingTemperature().getMaxTemp()).isEqualTo(18);
        assertThat(wine.getPriceRange().getMinPrice()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(wine.getTasteProfile().getBody()).isZero();
        assertThat(wine.getTasteProfile().getAcidity()).isEqualTo(40);
        verify(wines).save(wine);
    }

    @Test
    void explicitClearRemovesOnlyTheRequestedOptionalField() throws Exception {
        Wine wine = Wine.create("Reserva", UUID.randomUUID(), WineType.RED, UUID.randomUUID());
        wine.replaceDescriptions("Español", "English");
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        var command = mapper.readValue("{\"wineId\":\"" + wine.getId()
                + "\",\"clearFields\":[\"descriptionEn\"]}", UpdateWineCommand.class);
        new UpdateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(command);
        assertThat(wine.getDescriptionEn()).isNull();
        assertThat(wine.getDescriptionEs()).isEqualTo("Español");
    }

    /** #568 S3/S4: the editor sets each grape's share, which also sets the grapes, and the vineyard range. */
    @Test
    void createsAWineWithItsSharesAndVineyardAltitude() throws Exception {
        when(wines.save(any())).thenAnswer(call -> call.getArgument(0));
        var command = mapper.readValue("{\"name\":\"Red Blend\",\"wineryId\":\"" + UUID.randomUUID()
                + "\",\"wineType\":\"RED\",\"grapes\":[\"Syrah\"],\"grapeComposition\":[{\"grape\":\"Pinot Noir\","
                + "\"percent\":30},{\"grape\":\"Merlot\",\"percent\":70}],\"vineyardAltitudeMinMeters\":300,"
                + "\"vineyardAltitudeMaxMeters\":400}", CreateWineCommand.class);

        new CreateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(command);

        verify(wines).save(argThat(wine -> wine.getGrapes().equals(List.of("Merlot", "Pinot Noir"))
                && wine.getGrapeComposition().describe().equals("70% Merlot, 30% Pinot Noir")
                && wine.getVineyardAltitude().equals(VineyardAltitude.of(300, 400))));
    }

    @Test
    void createsAWineWithoutSharesOrAltitudeAsBefore() throws Exception {
        when(wines.save(any())).thenAnswer(call -> call.getArgument(0));
        var command = mapper.readValue("{\"name\":\"Reserva\",\"wineryId\":\"" + UUID.randomUUID()
                + "\",\"wineType\":\"RED\",\"grapes\":[\"Malbec\"]}", CreateWineCommand.class);

        new CreateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(command);

        verify(wines).save(argThat(wine -> wine.getGrapes().equals(List.of("Malbec"))
                && wine.getGrapeComposition() == null && wine.getVineyardAltitude() == null));
    }

    @Test
    void refusesImpossibleSharesOrAnIncompleteAltitude() throws Exception {
        var shares = mapper.readValue("{\"name\":\"Blend\",\"wineryId\":\"" + UUID.randomUUID()
                + "\",\"wineType\":\"RED\",\"grapeComposition\":[{\"grape\":\"Merlot\",\"percent\":80},"
                + "{\"grape\":\"Malbec\",\"percent\":30}]}", CreateWineCommand.class);
        assertThatThrownBy(() -> new CreateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(shares))
                .isInstanceOf(DomainException.class).extracting("code").isEqualTo("INVALID_GRAPE_COMPOSITION");

        Wine wine = Wine.create("Reserva", UUID.randomUUID(), WineType.RED, UUID.randomUUID());
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        var altitude = mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"vineyardAltitudeMinMeters\":900}",
                UpdateWineCommand.class);
        assertThatThrownBy(() -> new UpdateWineCommandHandler(wines, mock(RecommendWineService.class))
                .execute(altitude)).isInstanceOf(DomainException.class).extracting("code")
                .isEqualTo("INVALID_VINEYARD_ALTITUDE");
    }

    @Test
    void updatesAndClearsTheSharesAndTheVineyardAltitude() throws Exception {
        Wine wine = Wine.create("Red Blend", UUID.randomUUID(), WineType.RED, UUID.randomUUID());
        wine.updateGrapes(List.of("Merlot", "Pinot Noir"));
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        UpdateWineCommandHandler handler = new UpdateWineCommandHandler(wines, mock(RecommendWineService.class));

        handler.execute(mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"grapeComposition\":["
                + "{\"grape\":\"Pinot Noir\",\"percent\":30},{\"grape\":\"Merlot\",\"percent\":70}],"
                + "\"vineyardAltitudeMinMeters\":300,\"vineyardAltitudeMaxMeters\":400}", UpdateWineCommand.class));
        assertThat(wine.getGrapes()).containsExactly("Merlot", "Pinot Noir");
        assertThat(wine.getGrapeComposition().describe()).isEqualTo("70% Merlot, 30% Pinot Noir");
        assertThat(wine.getVineyardAltitude()).isEqualTo(VineyardAltitude.of(300, 400));

        handler.execute(mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"vineyardAltitudeMaxMeters\":500}",
                UpdateWineCommand.class));
        assertThat(wine.getVineyardAltitude()).as("one end keeps the other").isEqualTo(VineyardAltitude.of(300, 500));

        handler.execute(mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"bodyScore\":10}",
                UpdateWineCommand.class));
        assertThat(wine.getGrapeComposition().describe()).as("an unrelated update keeps the shares")
                .isEqualTo("70% Merlot, 30% Pinot Noir");

        handler.execute(mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"clearFields\":[\"grapeComposition\","
                + "\"vineyardAltitudeMinMeters\",\"vineyardAltitudeMaxMeters\"]}", UpdateWineCommand.class));
        assertThat(wine.getGrapeComposition()).isNull();
        assertThat(wine.getGrapes()).as("clearing the shares keeps the grapes").containsExactly("Merlot", "Pinot Noir");
        assertThat(wine.getVineyardAltitude()).isNull();
    }

    /** #568: web and mobile send every grape with a nullable percent, and [] when the wine has no grapes. */
    @Test
    void namesOnlySharesSetTheGrapesAndAnEmptyListRemovesThem() throws Exception {
        when(wines.save(any())).thenAnswer(call -> call.getArgument(0));
        new CreateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(mapper.readValue(
                "{\"name\":\"Corte\",\"wineryId\":\"" + UUID.randomUUID() + "\",\"wineType\":\"RED\","
                        + "\"grapeComposition\":[{\"grape\":\"Malbec\",\"percent\":null},"
                        + "{\"grape\":\"Syrah\",\"percent\":null}]}", CreateWineCommand.class));
        verify(wines).save(argThat(wine -> wine.getGrapes().equals(List.of("Malbec", "Syrah"))
                && !wine.getGrapeComposition().hasPercentages()));

        new CreateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(mapper.readValue(
                "{\"name\":\"Sin uvas\",\"wineryId\":\"" + UUID.randomUUID() + "\",\"wineType\":\"RED\","
                        + "\"grapes\":[\"Malbec\"],\"grapeComposition\":[]}", CreateWineCommand.class));
        verify(wines).save(argThat(wine -> "Sin uvas".equals(wine.getName()) && wine.getGrapes().isEmpty()
                && wine.getGrapeComposition() == null));

        Wine wine = Wine.create("Red Blend", UUID.randomUUID(), WineType.RED, UUID.randomUUID());
        wine.updateGrapeComposition(GrapeComposition.of(List.of(new Share("Merlot", 70), new Share("Pinot Noir", 30))));
        when(wines.findById(wine.getId())).thenReturn(Optional.of(wine));
        UpdateWineCommandHandler handler = new UpdateWineCommandHandler(wines, mock(RecommendWineService.class));

        handler.execute(mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"grapeComposition\":["
                + "{\"grape\":\"Merlot\",\"percent\":null},{\"grape\":\"Malbec\",\"percent\":null}]}",
                UpdateWineCommand.class));
        assertThat(wine.getGrapes()).containsExactly("Merlot", "Malbec");
        assertThat(wine.getGrapeComposition().hasPercentages()).isFalse();

        handler.execute(mapper.readValue("{\"wineId\":\"" + wine.getId() + "\",\"grapeComposition\":[]}",
                UpdateWineCommand.class));
        assertThat(wine.getGrapes()).isEmpty();
        assertThat(wine.getGrapeComposition()).isNull();
    }

    @Test
    void createsBothDescriptionsScoresAndInactiveFlag() throws Exception {
        when(wines.save(any())).thenAnswer(call -> call.getArgument(0));
        var command = mapper.readValue("{\"name\":\"Reserva\",\"wineryId\":\"" + UUID.randomUUID()
                + "\",\"wineType\":\"RED\",\"descriptionEs\":\"ES\",\"descriptionEn\":\"EN\","
                + "\"bodyScore\":0,\"isActive\":false}", CreateWineCommand.class);
        new CreateWineCommandHandler(wines, mock(RecommendWineService.class)).execute(command);
        verify(wines).save(argThat(wine ->
                "EN".equals(wine.getDescriptionEn()) && "ES".equals(wine.getDescriptionEs())
                        && wine.getTasteProfile().getBody() == 0 && !wine.isActive()));
    }
}
