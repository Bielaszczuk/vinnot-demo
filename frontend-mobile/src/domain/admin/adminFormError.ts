/**
 * Maps backend error codes of catalog administration (GlobalExceptionHandler) to message
 * keys, so a failed save says what went wrong instead of a generic error.
 */

type ErrorKeys = Readonly<Record<string, string>>;

/** Route rules: a published route needs stops, and every stop of it needs coordinates. */
export const ADMIN_ROUTE_ERROR_KEYS: ErrorKeys = {
  CANNOT_PUBLISH: "admin.routes.errors.cannotPublish",
  ROUTE_STOP_COORDINATES_REQUIRED: "admin.routes.errors.stopCoordinatesRequired",
};

/** Winery rules: the country and region must exist and coordinates travel as a pair. */
export const ADMIN_WINERY_ERROR_KEYS: ErrorKeys = {
  COUNTRY_NOT_FOUND: "admin.wineries.errors.countryNotFound",
  REGION_NOT_FOUND: "admin.wineries.errors.regionNotFound",
  INVALID_COORDINATES: "admin.wineries.errors.invalidCoordinates",
};

/** Wine rules: vintages start at 1900, grape shares are whole percents adding up to 100 at most, altitude 0..6000 m. */
export const ADMIN_WINE_ERROR_KEYS: ErrorKeys = {
  INVALID_VINTAGE: "admin.wines.errors.invalidVintage",
  INVALID_GRAPE_COMPOSITION: "admin.wines.errors.invalidGrapeComposition",
  INVALID_VINEYARD_ALTITUDE: "admin.wines.errors.invalidVineyardAltitude",
};

/** `resource` holds the codes of the form's own rules, checked before the shared ones. */
export function adminFormErrorKey(code: string | undefined, fallback: string, resource?: ErrorKeys): string {
  const specific = code ? resource?.[code] : undefined;
  if (specific) return specific;
  switch (code) {
    case "DUPLICATE_ENTRY":
      return "forms.errors.duplicate";
    case "DATA_INTEGRITY_VIOLATION":
      return "forms.errors.integrity";
    case "INVALID_DATE":
      return "forms.errors.invalidDate";
    case "REQUEST_BODY_TOO_LARGE":
      return "forms.errors.tooLarge";
    case "CONCURRENT_UPDATE":
      return "forms.errors.concurrentUpdate";
    case "NOT_FOUND":
      return "forms.errors.notFound";
    case "FORBIDDEN":
      return "forms.errors.forbidden";
    case "E1001":
    case "INVALID_REQUEST":
      return "forms.errors.invalid";
    default:
      return fallback;
  }
}
