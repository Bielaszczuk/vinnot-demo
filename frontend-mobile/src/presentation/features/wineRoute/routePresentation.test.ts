import { describe, expect, it } from "@jest/globals";
import { formatRouteDistance, formatRouteLength } from "./routePresentation";

const t = (key: string, options?: { count?: number }) => `${key}:${options?.count}`;

describe("formatRouteLength", () => {
  it("shows minutes when the route has them", () => {
    expect(formatRouteLength(90, 2, t)).toBe("1h 30min");
    expect(formatRouteLength(45, null, t)).toBe("45 min");
  });

  it("shows days, not minutes, when the route only has days", () => {
    expect(formatRouteLength(0, 2, t)).toBe("wineRoutes.days:2");
  });

  it("shows nothing when the route has no length", () => {
    expect(formatRouteLength(0, null, t)).toBe("");
    expect(formatRouteLength(0, 0, t)).toBe("");
  });
});

describe("formatRouteDistance", () => {
  it("shows metres below a kilometre and one decimal above", () => {
    expect(formatRouteDistance(0.4)).toBe("400 m");
    expect(formatRouteDistance(12.34)).toBe("12.3 km");
  });

  it("shows nothing when the route has no distance, so the screens hide it", () => {
    expect(formatRouteDistance(0)).toBe("");
    expect(formatRouteDistance(null)).toBe("");
  });
});
