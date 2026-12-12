import {
  catalogSuggestionErrorKey,
  isSuggestionSettled,
  needsCatalogChoice,
  proposalText,
  proposedValuesOf,
  sourceLabel,
  takesCatalogChoice,
  toCatalogSuggestionApproval,
} from "./catalogSuggestion";

const match = { id: "region-1", name: "Valle de Uco" };

describe("catalog suggestion rules", () => {
  it("asks for a catalog choice only for a region or country without a match", () => {
    expect(needsCatalogChoice({ field: "REGION", catalogMatch: null })).toBe(true);
    expect(needsCatalogChoice({ field: "COUNTRY", catalogMatch: null })).toBe(true);
    expect(needsCatalogChoice({ field: "REGION", catalogMatch: match })).toBe(false);
    expect(needsCatalogChoice({ field: "GRAPES", catalogMatch: null })).toBe(false);
    expect(takesCatalogChoice({ field: "GRAPES" })).toBe(false);
    expect(takesCatalogChoice({ field: "COUNTRY" })).toBe(true);
  });

  it("approves a vineyard altitude with no catalog choice", () => {
    expect(takesCatalogChoice({ field: "ALTITUDE" })).toBe(false);
    expect(needsCatalogChoice({ field: "ALTITUDE", catalogMatch: null })).toBe(false);
    expect(toCatalogSuggestionApproval({ field: "ALTITUDE", catalogMatch: null }, "region-1")).toEqual({
      ok: true,
      catalogId: null,
    });
  });

  it("never sends a catalog choice for grapes", () => {
    expect(toCatalogSuggestionApproval({ field: "GRAPES", catalogMatch: null }, "grape-1")).toEqual({
      ok: true,
      catalogId: null,
    });
  });

  it("approves a matched region as it is, or with the reviewer's override", () => {
    expect(toCatalogSuggestionApproval({ field: "REGION", catalogMatch: match }, null)).toEqual({
      ok: true,
      catalogId: null,
    });
    expect(toCatalogSuggestionApproval({ field: "REGION", catalogMatch: match }, "region-2")).toEqual({
      ok: true,
      catalogId: "region-2",
    });
  });

  it("refuses to approve an unmatched country until a catalog entry is chosen", () => {
    expect(toCatalogSuggestionApproval({ field: "COUNTRY", catalogMatch: null }, null)).toEqual({
      ok: false,
      error: "CHOICE_REQUIRED",
    });
    expect(toCatalogSuggestionApproval({ field: "COUNTRY", catalogMatch: null }, "country-1")).toEqual({
      ok: true,
      catalogId: "country-1",
    });
  });

  it("translates every refusal code and falls back to a generic message", () => {
    expect(catalogSuggestionErrorKey("CATALOG_SUGGESTION_OUTDATED")).toBe("admin.catalogSuggestions.errors.outdated");
    expect(catalogSuggestionErrorKey("CATALOG_SUGGESTION_UNRESOLVED")).toBe(
      "admin.catalogSuggestions.errors.unresolved",
    );
    expect(catalogSuggestionErrorKey("CATALOG_SUGGESTION_ALREADY_REVIEWED")).toBe(
      "admin.catalogSuggestions.errors.alreadyReviewed",
    );
    expect(catalogSuggestionErrorKey("INVALID_CATALOG_SUGGESTION_CHOICE")).toBe(
      "admin.catalogSuggestions.errors.invalidChoice",
    );
    expect(catalogSuggestionErrorKey("NOT_FOUND")).toBe("admin.catalogSuggestions.errors.notFound");
    expect(catalogSuggestionErrorKey("SOMETHING_ELSE")).toBe("admin.catalogSuggestions.errors.generic");
    expect(catalogSuggestionErrorKey(undefined)).toBe("admin.catalogSuggestions.errors.generic");
  });

  it("treats a missing or already reviewed suggestion as settled", () => {
    expect(isSuggestionSettled("NOT_FOUND")).toBe(true);
    expect(isSuggestionSettled("CATALOG_SUGGESTION_ALREADY_REVIEWED")).toBe(true);
    expect(isSuggestionSettled("CATALOG_SUGGESTION_OUTDATED")).toBe(false);
    expect(isSuggestionSettled(undefined)).toBe(false);
  });

  it("shows the grape names, or the single proposed value", () => {
    expect(proposedValuesOf({ proposedValue: "Malbec, Cabernet Franc", proposedValues: ["Malbec", "Cabernet Franc"] }))
      .toEqual(["Malbec", "Cabernet Franc"]);
    expect(proposedValuesOf({ proposedValue: "Argentina", proposedValues: [] })).toEqual(["Argentina"]);
  });

  const formatNumber = (value: number) => value.toLocaleString("es-AR");
  const base = { proposedValue: "", proposedValues: [], proposedComposition: null, proposedAltitude: null };

  it("reads a grape proposal with each share, a blend without shares by its names, and an altitude as a range", () => {
    expect(proposalText({
      ...base,
      field: "GRAPES",
      proposedValue: "Merlot, Pinot Noir",
      proposedValues: ["Merlot", "Pinot Noir"],
      proposedComposition: [{ grape: "Merlot", percent: 70 }, { grape: "Pinot Noir", percent: 30 }],
    }, formatNumber)).toBe("70% Merlot · 30% Pinot Noir");
    expect(proposalText({ ...base, field: "GRAPES", proposedValue: "Malbec, Syrah", proposedValues: ["Malbec", "Syrah"] },
      formatNumber)).toBe("Malbec, Syrah");
    expect(proposalText({ ...base, field: "ALTITUDE", proposedValue: "1100-1300", proposedAltitude: { minMeters: 1100, maxMeters: 1300 } },
      formatNumber)).toBe("1.100–1.300 m");
    expect(proposalText({ ...base, field: "ALTITUDE", proposedValue: "1450", proposedAltitude: null }, formatNumber)).toBe("1450");
  });

  it("reads a region or country through the given display name", () => {
    expect(proposalText({ ...base, field: "COUNTRY", proposedValue: "AR" }, formatNumber, (value) => `country:${value}`))
      .toBe("country:AR");
    expect(proposalText({ ...base, field: "REGION", proposedValue: "Valle de Uco", proposedValues: ["Valle de Uco"] }, formatNumber))
      .toBe("Valle de Uco");
  });

  it("names a source by its title, or by its site when it has none", () => {
    expect(sourceLabel({ url: "https://www.patagoniawines.com/red-blend", title: " Piedra Parada Red Blend " }))
      .toBe("Piedra Parada Red Blend");
    expect(sourceLabel({ url: "https://www.patagoniawines.com/red-blend", title: null })).toBe("patagoniawines.com");
    expect(sourceLabel({ url: "http://vinos.example.org:8080/x?y=1", title: "  " })).toBe("vinos.example.org");
    expect(sourceLabel({ url: "not a url", title: null })).toBe("not a url");
  });
});
