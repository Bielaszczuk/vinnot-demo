import {
  ADMIN_ROUTE_ERROR_KEYS,
  ADMIN_WINE_ERROR_KEYS,
  ADMIN_WINERY_ERROR_KEYS,
  adminFormErrorKey,
} from "./adminFormError";

it("names known backend failures and falls back otherwise", () => {
  expect(adminFormErrorKey("DUPLICATE_ENTRY", "f")).toBe("forms.errors.duplicate");
  expect(adminFormErrorKey("CONCURRENT_UPDATE", "f")).toBe("forms.errors.concurrentUpdate");
  expect(adminFormErrorKey("NOT_FOUND", "f")).toBe("forms.errors.notFound");
  expect(adminFormErrorKey("FORBIDDEN", "f")).toBe("forms.errors.forbidden");
  expect(adminFormErrorKey("E1001", "f")).toBe("forms.errors.invalid");
  expect(adminFormErrorKey("INVALID_REQUEST", "f")).toBe("forms.errors.invalid");
  expect(adminFormErrorKey("DATA_INTEGRITY_VIOLATION", "f")).toBe("forms.errors.integrity");
  expect(adminFormErrorKey("INVALID_DATE", "f")).toBe("forms.errors.invalidDate");
  expect(adminFormErrorKey("REQUEST_BODY_TOO_LARGE", "f")).toBe("forms.errors.tooLarge");
  expect(adminFormErrorKey(undefined, "f")).toBe("f");
});

it("names the catalog rules of each resource before the shared messages", () => {
  expect(adminFormErrorKey("CANNOT_PUBLISH", "f", ADMIN_ROUTE_ERROR_KEYS)).toBe("admin.routes.errors.cannotPublish");
  expect(adminFormErrorKey("ROUTE_STOP_COORDINATES_REQUIRED", "f", ADMIN_ROUTE_ERROR_KEYS)).toBe(
    "admin.routes.errors.stopCoordinatesRequired",
  );
  expect(adminFormErrorKey("COUNTRY_NOT_FOUND", "f", ADMIN_WINERY_ERROR_KEYS)).toBe("admin.wineries.errors.countryNotFound");
  expect(adminFormErrorKey("REGION_NOT_FOUND", "f", ADMIN_WINERY_ERROR_KEYS)).toBe("admin.wineries.errors.regionNotFound");
  expect(adminFormErrorKey("INVALID_COORDINATES", "f", ADMIN_WINERY_ERROR_KEYS)).toBe(
    "admin.wineries.errors.invalidCoordinates",
  );
  expect(adminFormErrorKey("INVALID_VINTAGE", "f", ADMIN_WINE_ERROR_KEYS)).toBe("admin.wines.errors.invalidVintage");
  expect(adminFormErrorKey("INVALID_GRAPE_COMPOSITION", "f", ADMIN_WINE_ERROR_KEYS)).toBe(
    "admin.wines.errors.invalidGrapeComposition",
  );
  expect(adminFormErrorKey("INVALID_VINEYARD_ALTITUDE", "f", ADMIN_WINE_ERROR_KEYS)).toBe(
    "admin.wines.errors.invalidVineyardAltitude",
  );
  expect(adminFormErrorKey("DUPLICATE_ENTRY", "f", ADMIN_ROUTE_ERROR_KEYS)).toBe("forms.errors.duplicate");
  expect(adminFormErrorKey("CANNOT_PUBLISH", "f")).toBe("f");
});
