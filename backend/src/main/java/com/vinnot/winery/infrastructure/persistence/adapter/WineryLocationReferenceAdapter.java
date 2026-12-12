package com.vinnot.winery.infrastructure.persistence.adapter;

import com.vinnot.region.domain.repository.CountryRepository;
import com.vinnot.region.domain.repository.RegionRepository;
import com.vinnot.winery.application.port.out.WineryLocationReferencePort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Resolves winery country and region references through the region module repositories.
 */
@Component
@RequiredArgsConstructor
public class WineryLocationReferenceAdapter implements WineryLocationReferencePort {

    private final CountryRepository countryRepository;
    private final RegionRepository regionRepository;

    @Override
    public boolean countryExists(UUID countryId) {
        return countryRepository.findById(countryId).isPresent();
    }

    @Override
    public boolean regionExists(UUID regionId) {
        return regionRepository.findById(regionId).isPresent();
    }
}
