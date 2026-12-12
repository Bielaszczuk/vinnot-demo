import {
  locationGateway,
  type DeviceLocationPermission,
  type DeviceLocationPermissionStatus,
} from "@/infrastructure/device/location.gateway";

export type LocationFailure = "permission_denied" | "location_unavailable";

export type CurrentLocationResult =
  | {
      ok: true;
      latitude: number;
      longitude: number;
    }
  | {
      ok: false;
      reason: LocationFailure;
    };

export interface CountryLocation {
  country: string | null;
  countryCode: string | null;
}

export interface Coordinates {
  latitude: number;
  longitude: number;
}

export type LocationPermissionStatus = DeviceLocationPermissionStatus;
export type LocationPermission = DeviceLocationPermission;

/** A position this recent is reused instead of asking the device for a new fix. */
export const LOCATION_CACHE_TTL_MS = 5 * 60 * 1000;

let cachedPosition: { coordinates: Coordinates; resolvedAt: number } | null = null;
let pendingPosition: Promise<Coordinates> | null = null;

/** One device fix shared by every screen: concurrent callers wait for the same request. */
function sharedPosition(): Promise<Coordinates> {
  if (cachedPosition && Date.now() - cachedPosition.resolvedAt < LOCATION_CACHE_TTL_MS) {
    return Promise.resolve(cachedPosition.coordinates);
  }
  pendingPosition ??= locationGateway
    .getCurrentPosition()
    .then((coordinates) => {
      cachedPosition = { coordinates, resolvedAt: Date.now() };
      return coordinates;
    })
    .finally(() => {
      pendingPosition = null;
    });
  return pendingPosition;
}

async function locate(): Promise<CurrentLocationResult> {
  try {
    return { ok: true, ...(await sharedPosition()) };
  } catch {
    return { ok: false, reason: "location_unavailable" };
  }
}

export const locationService = {
  /** Asks for the permission when needed, then returns the shared position. */
  async getCurrentLocation(): Promise<CurrentLocationResult> {
    try {
      const granted = await locationGateway.requestForegroundPermission();
      if (!granted) {
        return { ok: false, reason: "permission_denied" };
      }
    } catch {
      return { ok: false, reason: "location_unavailable" };
    }
    return locate();
  },

  /** Current permission, without showing the system prompt. */
  async readPermission(): Promise<LocationPermission> {
    try {
      return await locationGateway.getForegroundPermission();
    } catch {
      return { status: "undetermined", canAskAgain: true };
    }
  },

  /** Shows the system prompt (when the system still allows it) and returns the outcome. */
  async requestPermission(): Promise<LocationPermission> {
    try {
      const granted = await locationGateway.requestForegroundPermission();
      if (granted) return { status: "granted", canAskAgain: true };
      return await locationGateway.getForegroundPermission();
    } catch {
      return { status: "denied", canAskAgain: false };
    }
  },

  /** Shared position for a permission already granted; never prompts. */
  getGrantedLocation(): Promise<CurrentLocationResult> {
    return locate();
  },

  async resolveCountry(coordinates: Coordinates): Promise<CountryLocation | null> {
    try {
      const place = await locationGateway.reverseGeocode(coordinates);
      if (!place) return null;

      return {
        country: place.country,
        countryCode: place.isoCountryCode,
      };
    } catch {
      return null;
    }
  },
};
