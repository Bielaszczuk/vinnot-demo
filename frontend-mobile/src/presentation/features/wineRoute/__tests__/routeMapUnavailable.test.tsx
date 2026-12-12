import { render, screen } from "@testing-library/react-native";
import { Image } from "expo-image";
import { RouteMap } from "../RouteMap";
import { illustrations } from "@/shared/illustrations";
import type { RouteStop } from "@/domain/route/route.types";

jest.mock("react-native-maps", () => ({ __esModule: true, default: () => null, Marker: () => null, Polyline: () => null }));
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("../useRouteNavigation", () => ({ useRouteNavigation: () => ({ openRoute: jest.fn() }) }));

it("draws a route without mappable stops with the map unavailable illustration", () => {
  render(<RouteMap stops={[{ id: "s1", name: "Bodega", location: { latitude: null, longitude: null } } as unknown as RouteStop]} />);
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.mapUnavailable);
  expect(screen.getByRole("header", { name: "wineRoutes.mapUnavailable" })).toBeTruthy();
  expect(screen.getByText("wineRoutes.mapUnavailableDesc")).toBeTruthy();
});
