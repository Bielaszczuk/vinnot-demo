import { describe, expect, it } from "@jest/globals";
import {
  NO_SLIDE_DESIGN,
  SPOT_KEYS,
  parseSlideDesign,
  slideDesignErrors,
  toSlideDesignPayload,
  withLayout,
  type SlideDesign,
} from "./socialSlideDesign";

const chart = (versus: number | null = null) => ({
  kind: "DOTS" as const,
  from: null,
  to: null,
  rows: [{ label: "Cuerpo", value: 4, versus }],
});

describe("slide design", () => {
  it("knows the 40 spot illustrations of the backend catalog", () => {
    expect(SPOT_KEYS).toHaveLength(40);
    expect(SPOT_KEYS).toContain("soil-limestone");
    expect(SPOT_KEYS).toContain("food-dessert");
  });

  it("reads the design of a slide and keeps an older slide without one plain", () => {
    expect(parseSlideDesign({ layout: "chart", spot: "BARREL", chart: { kind: "bars", from: "", to: null,
      rows: [{ label: "Agua", value: 3, versus: null }] } })).toEqual({
      layout: "CHART", spot: "barrel", versusSpot: null,
      chart: { kind: "BARS", from: null, to: null, rows: [{ label: "Agua", value: 3, versus: null }] },
    });
    expect(parseSlideDesign({})).toEqual(NO_SLIDE_DESIGN);
    expect(parseSlideDesign({ layout: "SPOT", spot: "unknown-spot" })).toEqual({ ...NO_SLIDE_DESIGN, layout: "SPOT" });
  });

  it("switches the layout keeping only what the new one accepts", () => {
    const versus: SlideDesign = { layout: "VERSUS", spot: "glass-red", versusSpot: "glass-white", chart: chart(2) };
    expect(withLayout(versus, "SPOT")).toEqual({ layout: "SPOT", spot: "glass-red", versusSpot: null, chart: null });
    expect(withLayout(versus, null)).toEqual(NO_SLIDE_DESIGN);
    const toChart = withLayout(versus, "CHART");
    expect(toChart).toEqual({ layout: "CHART", spot: "glass-red", versusSpot: null,
      chart: { ...chart(), rows: [{ label: "Cuerpo", value: 4, versus: null }] } });
    expect(withLayout({ ...NO_SLIDE_DESIGN, layout: "SPOT" }, "CHART").chart).toEqual({
      kind: "DOTS", from: null, to: null, rows: [{ label: "", value: 3, versus: null }],
    });
    expect(withLayout({ layout: "CHART", spot: null, versusSpot: null, chart: chart() }, "VERSUS").chart).toBeNull();
  });

  it("names what the backend would refuse in a design", () => {
    expect(slideDesignErrors(NO_SLIDE_DESIGN)).toEqual([]);
    expect(slideDesignErrors({ ...NO_SLIDE_DESIGN, layout: "CHART" })).toEqual(["SLIDE_CHART_REQUIRED"]);
    expect(slideDesignErrors({ layout: "CHART", spot: null, versusSpot: null,
      chart: { kind: "SCALE", from: " ", to: "Full", rows: [{ label: "x".repeat(25), value: 6, versus: null }] } }))
      .toEqual(["SLIDE_CHART_SCALE_ENDS", "SLIDE_CHART_LABEL", "SLIDE_CHART_VALUE"]);
    expect(slideDesignErrors({ layout: "CHART", spot: null, versusSpot: null,
      chart: { ...chart(), rows: [] } })).toEqual(["SLIDE_CHART_ROWS"]);
    expect(slideDesignErrors({ layout: "VERSUS", spot: "rain", versusSpot: "barrel",
      chart: { ...chart(), rows: [{ label: "A", value: 2, versus: null }] } })).toEqual(["SLIDE_CHART_VERSUS"]);
    expect(slideDesignErrors({ layout: "VERSUS", spot: "rain", versusSpot: "barrel", chart: chart(5) })).toEqual([]);
  });

  it("requires both spots on a versus slide, with or without a chart", () => {
    expect(slideDesignErrors({ layout: "VERSUS", spot: null, versusSpot: null, chart: null })).toEqual(["SLIDE_VERSUS_SPOTS"]);
    expect(slideDesignErrors({ layout: "VERSUS", spot: "rain", versusSpot: null, chart: chart(5) })).toEqual(["SLIDE_VERSUS_SPOTS"]);
    expect(slideDesignErrors({ layout: "VERSUS", spot: null, versusSpot: "barrel",
      chart: { ...chart(), rows: [{ label: "A", value: 2, versus: null }] } })).toEqual(["SLIDE_CHART_VERSUS", "SLIDE_VERSUS_SPOTS"]);
    expect(slideDesignErrors({ layout: "VERSUS", spot: "rain", versusSpot: "barrel", chart: null })).toEqual([]);
    expect(slideDesignErrors({ layout: "SPOT", spot: null, versusSpot: null, chart: null })).toEqual([]);
  });

  it("sends a trimmed design, with empty scale ends left out", () => {
    expect(toSlideDesignPayload({ layout: "CHART", spot: "rain", versusSpot: null,
      chart: { kind: "SCALE", from: " Ligero ", to: " ", rows: [{ label: " Cuerpo ", value: 2, versus: null }] } }))
      .toEqual({ layout: "CHART", spot: "rain", versusSpot: null,
        chart: { kind: "SCALE", from: "Ligero", to: null, rows: [{ label: "Cuerpo", value: 2, versus: null }] } });
    expect(toSlideDesignPayload(NO_SLIDE_DESIGN)).toEqual(NO_SLIDE_DESIGN);
  });
});
