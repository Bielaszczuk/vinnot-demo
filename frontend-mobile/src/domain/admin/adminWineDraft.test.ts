import {
  adminWineSection,
  parseOptionalDecimal,
  toAdminWineDraft,
  toAdminWinePayload,
  validateAdminWineDraft,
  type AdminWineDraft,
} from "./adminWineDraft";

const valid = (patch: Partial<AdminWineDraft> = {}): AdminWineDraft => ({
  ...toAdminWineDraft(),
  name: "Malbec",
  wineryId: "w-1",
  wineryName: "Norte",
  ...patch,
});

describe("admin wine draft", () => {
  it("starts a new wine as an active red with nothing else", () => {
    expect(toAdminWineDraft()).toMatchObject({ wineType: "RED", isActive: true, isFeatured: false, vintage: null, grapes: [] });
  });

  it("accepts a complete wine", () => {
    expect(validateAdminWineDraft(valid({ alcoholContent: "13,5", priceMin: "10", priceMax: "10" }))).toEqual([]);
  });

  it("requires a name and a winery", () => {
    expect(validateAdminWineDraft(valid({ name: "  ", wineryId: "" }))).toEqual([
      { field: "name", code: "nameRequired" },
      { field: "wineryId", code: "wineryRequired" },
    ]);
  });

  it("mirrors the backend limits", () => {
    expect(
      validateAdminWineDraft(
        valid({
          name: "x".repeat(256),
          style: "s".repeat(101),
          grapes: Array.from({ length: 51 }, (_, index) => `g${index}`),
          alcoholContent: "101",
          priceMin: "-1",
          priceMax: "abc",
          imageUrl: "h".repeat(501),
        }),
      ).map((error) => error.code),
    ).toEqual(["nameTooLong", "styleTooLong", "tooManyGrapes", "alcoholInvalid", "priceInvalid", "priceInvalid", "imageUrlTooLong"]);
  });

  it("rejects a maximum price below the minimum", () => {
    expect(validateAdminWineDraft(valid({ priceMin: "30", priceMax: "20" }))).toEqual([{ field: "priceMax", code: "priceRange" }]);
  });

  it("assigns every field to its section", () => {
    expect(["name", "wineryId", "vintage", "grapes", "allergens", "descriptionEn", "imageUrl", "priceMax", "bodyScore"].map(adminWineSection))
      .toEqual(["general", "general", "general", "composition", "composition", "descriptions", "media", "media", "taste"]);
  });

  it("parses decimals typed with a comma and leaves blanks empty", () => {
    expect(parseOptionalDecimal(" 13,5 ")).toBe(13.5);
    expect(parseOptionalDecimal("")).toBeNull();
    expect(parseOptionalDecimal("x")).toBeNaN();
  });

  it("builds the request body with trimmed text and null blanks", () => {
    expect(toAdminWinePayload(valid({ name: " Malbec ", style: " ", alcoholContent: "x", priceMin: "1500" }))).toEqual({
      name: "Malbec",
      wineType: "RED",
      wineryId: "w-1",
      vintage: null,
      style: null,
      grapes: [],
      allergens: [],
      alcoholContent: null,
      descriptionEs: null,
      descriptionEn: null,
      imageUrl: null,
      priceMin: 1500,
      priceMax: null,
      isFeatured: false,
      isActive: true,
      acidityScore: null,
      tanninScore: null,
      bodyScore: null,
      sweetnessScore: null,
      vineyardAltitudeMinMeters: null,
      vineyardAltitudeMaxMeters: null,
    });
  });

  it("starts from the wine's shares and altitude, and blank when it has none", () => {
    expect(toAdminWineDraft({
      id: "wine-1",
      name: "Red Blend",
      grapes: ["Merlot", "Pinot Noir"],
      grapeComposition: [{ grape: "Merlot", percent: 70 }, { grape: "Pinot Noir", percent: null }],
      vineyardAltitudeMinMeters: 400,
      vineyardAltitudeMaxMeters: 450,
    } as Parameters<typeof toAdminWineDraft>[0])).toMatchObject({
      grapePercents: { Merlot: "70" },
      altitudeMin: "400",
      altitudeMax: "450",
    });
    expect(toAdminWineDraft()).toMatchObject({ grapePercents: {}, altitudeMin: "", altitudeMax: "" });
  });

  it("sends every grape with its share, names only without one, and a single altitude as min = max", () => {
    expect(toAdminWinePayload(valid({
      grapes: ["Merlot", "Pinot Noir", "Malbec"],
      grapePercents: { Merlot: " 70 ", "Pinot Noir": "30", Syrah: "50" },
      altitudeMin: "1100",
      altitudeMax: "1300",
    }))).toMatchObject({
      grapes: ["Merlot", "Pinot Noir", "Malbec"],
      grapeComposition: [
        { grape: "Merlot", percent: 70 },
        { grape: "Pinot Noir", percent: 30 },
        { grape: "Malbec", percent: null },
      ],
      vineyardAltitudeMinMeters: 1100,
      vineyardAltitudeMaxMeters: 1300,
    });
    expect(toAdminWinePayload(valid({ grapes: ["Malbec"], altitudeMin: "950" }))).toMatchObject({
      vineyardAltitudeMinMeters: 950,
      vineyardAltitudeMaxMeters: 950,
    });
    expect(toAdminWinePayload(valid({ altitudeMax: "1200" }))).toMatchObject({
      vineyardAltitudeMinMeters: 1200,
      vineyardAltitudeMaxMeters: 1200,
    });
  });

  it("leaves the composition out when no share is typed and the wine stores none, like the web editor", () => {
    const payload = toAdminWinePayload(valid({ grapes: ["Malbec", "malbec"] }));
    expect(payload).not.toHaveProperty("grapeComposition");
    expect(payload.grapes).toEqual(["Malbec", "malbec"]);
  });

  it("keeps a stored composition in step with the grapes, names only once its shares are cleared", () => {
    const stored = toAdminWineDraft({
      id: "wine-1",
      name: "Red Blend",
      grapes: ["Merlot", "Pinot Noir"],
      grapeComposition: [{ grape: "Merlot", percent: 70 }, { grape: "Pinot Noir", percent: 30 }],
    } as Parameters<typeof toAdminWineDraft>[0]);
    expect(toAdminWinePayload({ ...stored, grapePercents: {} }).grapeComposition).toEqual([
      { grape: "Merlot", percent: null },
      { grape: "Pinot Noir", percent: null },
    ]);
    expect(toAdminWinePayload({ ...stored, grapes: [], grapePercents: {} }).grapeComposition).toEqual([]);
  });

  it("accepts whole shares from 1 to 100 that add up to 100 at most", () => {
    expect(validateAdminWineDraft(valid({ grapes: ["Merlot", "Pinot Noir"], grapePercents: { Merlot: "70", "Pinot Noir": "30" } })))
      .toEqual([]);
    expect(validateAdminWineDraft(valid({ grapes: ["Merlot"], grapePercents: { Merlot: "100", Syrah: "abc" } }))).toEqual([]);
  });

  it("rejects a share outside 1..100 or not whole, and shares adding up to more than 100", () => {
    for (const share of ["0", "101", "12.5", "x"])
      expect(validateAdminWineDraft(valid({ grapes: ["Merlot"], grapePercents: { Merlot: share } })))
        .toEqual([{ field: "grapePercents", code: "grapePercentInvalid" }]);
    expect(validateAdminWineDraft(valid({ grapes: ["Merlot", "Malbec"], grapePercents: { Merlot: "70", Malbec: "40" } })))
      .toEqual([{ field: "grapePercents", code: "grapePercentTotal" }]);
  });

  it("accepts whole altitudes from 0 to 6000 with the minimum not above the maximum", () => {
    expect(validateAdminWineDraft(valid({ altitudeMin: "0", altitudeMax: "6000" }))).toEqual([]);
    expect(validateAdminWineDraft(valid({ altitudeMin: "1100", altitudeMax: "1100" }))).toEqual([]);
    expect(validateAdminWineDraft(valid({ altitudeMin: "6001", altitudeMax: "1.200" }))).toEqual([
      { field: "altitudeMin", code: "altitudeInvalid" },
      { field: "altitudeMax", code: "altitudeInvalid" },
    ]);
    expect(validateAdminWineDraft(valid({ altitudeMin: "1300", altitudeMax: "1100" }))).toEqual([
      { field: "altitudeMax", code: "altitudeRange" },
    ]);
  });

  it("opens the composition section for share and altitude errors", () => {
    expect(["grapePercents", "altitudeMin", "altitudeMax"].map(adminWineSection))
      .toEqual(["composition", "composition", "composition"]);
  });
});
