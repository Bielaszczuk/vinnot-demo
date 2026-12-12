package com.vinnot.winery.application.port.out;

import java.util.UUID;

/**
 * Checks that the country and region a winery points to exist, so a winery is never saved with a dangling
 * reference.
 */
public interface WineryLocationReferencePort {

    boolean countryExists(UUID countryId);

    boolean regionExists(UUID regionId);
}
