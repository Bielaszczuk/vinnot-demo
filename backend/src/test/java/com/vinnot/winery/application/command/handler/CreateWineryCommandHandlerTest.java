package com.vinnot.winery.application.command.handler;

import com.vinnot.winery.application.command.model.CreateWineryCommand;
import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.winery.application.port.out.WineryLocationReferencePort;
import com.vinnot.winery.application.port.out.WineryRepositoryPort;
import com.vinnot.winery.domain.model.Winery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.argThat;

class CreateWineryCommandHandlerTest {

    private final WineryRepositoryPort repository = mock(WineryRepositoryPort.class);
    private final WineryLocationReferencePort locationReferences = mock(WineryLocationReferencePort.class);
    private final CreateWineryCommandHandler handler = new CreateWineryCommandHandler(repository, locationReferences);

    @BeforeEach
    void everyLocationExists() {
        when(locationReferences.countryExists(any())).thenReturn(true);
        when(locationReferences.regionExists(any())).thenReturn(true);
    }

    @Test
    void createsCompleteWineryWithoutLosingLocalizedDescription() {
        UUID countryId = UUID.randomUUID();
        UUID regionId = UUID.randomUUID();
        var command = new CreateWineryCommand(
                "Catena", "Descripción", "Description", countryId, regionId,
                "Uco", "Mendoza", new BigDecimal("-32.9"),
                new BigDecimal("-68.8"), "wine@example.com", "+54",
                "https://wine.test", "logo.jpg", "hero.jpg", 1902);
        when(repository.save(any(Winery.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UUID id = handler.execute(command);

        assertThat(id).isNotNull();
        verify(repository).save(argThat(winery ->
                winery.getDescriptionEs().equals("Descripción")
                        && winery.getDescriptionEn().equals("Description")
                        && winery.getLocation().hasCoordinates()
                        && winery.getContactInfo().hasEmail()
                        && winery.getEstablishedYear() == 1902));
    }

    @Test
    void rejectsAnUnknownCountryOrRegionWithoutSaving() {
        UUID missingCountry = UUID.randomUUID();
        UUID missingRegion = UUID.randomUUID();
        when(locationReferences.countryExists(missingCountry)).thenReturn(false);
        when(locationReferences.regionExists(missingRegion)).thenReturn(false);

        assertThatThrownBy(() -> handler.execute(command(missingCountry, null, null, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("COUNTRY_NOT_FOUND");
        assertThatThrownBy(() -> handler.execute(command(UUID.randomUUID(), missingRegion, null, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("REGION_NOT_FOUND");
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsHalfACoordinatePairInsteadOfDroppingIt() {
        assertThatThrownBy(() -> handler.execute(command(UUID.randomUUID(), null, new BigDecimal("-32.9"), null)))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_COORDINATES");
        assertThatThrownBy(() -> handler.execute(command(UUID.randomUUID(), null, null, new BigDecimal("-68.8"))))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_COORDINATES");
        verify(repository, never()).save(any());
    }

    private static CreateWineryCommand command(UUID countryId, UUID regionId, BigDecimal latitude,
                                               BigDecimal longitude) {
        return new CreateWineryCommand("Winery", null, null, countryId, regionId, null, null, latitude, longitude,
                null, null, null, null, null, null);
    }
}
