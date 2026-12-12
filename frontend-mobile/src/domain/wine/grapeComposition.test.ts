import { describe, expect, it } from "@jest/globals";
import {
  formatGrapeComposition,
  formatVineyardAltitude,
  grapeCompositionOrNull,
  grapeLine,
  parseAltitudeMeters,
  parseGrapePercent,
} from "./grapeComposition";

const formatNumber = (value: number) => value.toLocaleString("es-AR");

describe("grape composition", () => {
  it("writes each grape after its share, joined by a middle dot", () => {
    expect(formatGrapeComposition([
      { grape: "Merlot", percent: 70 },
      { grape: "Pinot Noir", percent: 30 },
    ])).toBe("70% Merlot · 30% Pinot Noir");
  });

  it("writes only the name of a grape without a share", () => {
    expect(formatGrapeComposition([
      { grape: "Malbec", percent: 85 },
      { grape: "Petit Verdot", percent: null },
    ])).toBe("85% Malbec · Petit Verdot");
    expect(formatGrapeComposition([{ grape: "Merlot", percent: null }])).toBe("Merlot");
  });

  it("uses the composition when the wine has one and the grape names otherwise", () => {
    const composition = [{ grape: "Merlot", percent: 70 }, { grape: "Pinot Noir", percent: 30 }];
    expect(grapeLine(composition, ["Merlot", "Pinot Noir"], ", ")).toBe("70% Merlot · 30% Pinot Noir");
    expect(grapeLine(null, ["Malbec", "Syrah"], ", ")).toBe("Malbec, Syrah");
    expect(grapeLine(undefined, ["Malbec", "Syrah"], " · ")).toBe("Malbec · Syrah");
    expect(grapeLine([], ["Malbec"], ", ")).toBe("Malbec");
    expect(grapeLine(null, [], ", ")).toBe("");
  });

  it("keeps the named grapes of a backend composition and drops broken entries", () => {
    expect(grapeCompositionOrNull([
      { grape: " Merlot ", percent: 70 },
      { grape: "Pinot Noir", percent: null },
      { grape: "", percent: 10 },
      { grape: null, percent: 5 },
      { grape: "Syrah" },
    ])).toEqual([
      { grape: "Merlot", percent: 70 },
      { grape: "Pinot Noir", percent: null },
      { grape: "Syrah", percent: null },
    ]);
    expect(grapeCompositionOrNull(null)).toBeNull();
    expect(grapeCompositionOrNull(undefined)).toBeNull();
    expect(grapeCompositionOrNull([{ grape: " ", percent: 50 }])).toBeNull();
  });
});

describe("vineyard altitude", () => {
  it("writes a range with an en dash and a single value when both ends match", () => {
    expect(formatVineyardAltitude(1100, 1300, formatNumber)).toBe("1.100–1.300 m");
    expect(formatVineyardAltitude(950, 950, formatNumber)).toBe("950 m");
  });

  it("writes the one known end and nothing when the wine has no altitude", () => {
    expect(formatVineyardAltitude(1100, null, formatNumber)).toBe("1.100 m");
    expect(formatVineyardAltitude(undefined, 1300, formatNumber)).toBe("1.300 m");
    expect(formatVineyardAltitude(null, null, formatNumber)).toBeNull();
    expect(formatVineyardAltitude(undefined, undefined, formatNumber)).toBeNull();
  });
});

describe("numeric inputs", () => {
  it("reads a grape share as a whole number from 1 to 100", () => {
    expect(parseGrapePercent(" 70 ")).toBe(70);
    expect(parseGrapePercent("")).toBeNull();
    expect(parseGrapePercent("1")).toBe(1);
    expect(parseGrapePercent("100")).toBe(100);
    for (const invalid of ["0", "101", "12.5", "-3", "abc"]) expect(parseGrapePercent(invalid)).toBeNaN();
  });

  it("reads an altitude as whole meters from 0 to 6000", () => {
    expect(parseAltitudeMeters(" 1100 ")).toBe(1100);
    expect(parseAltitudeMeters("0")).toBe(0);
    expect(parseAltitudeMeters("6000")).toBe(6000);
    expect(parseAltitudeMeters(" ")).toBeNull();
    for (const invalid of ["6001", "1.100", "-1", "m"]) expect(parseAltitudeMeters(invalid)).toBeNaN();
  });
});
