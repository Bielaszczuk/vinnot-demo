import { fireEvent, render, screen } from "@testing-library/react-native";
import { Image } from "expo-image";
import { WineRouteDetailScreen } from "../WineRouteDetailScreen";
import { illustrations } from "@/shared/illustrations";

const mockReplace = jest.fn();
const mockBack = jest.fn();
jest.mock("expo-router", () => ({
  useRouter: () => ({ replace: mockReplace, back: mockBack, canGoBack: () => true }),
}));
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("react-native-safe-area-context", () => ({ useSafeAreaInsets: () => ({ top: 0, bottom: 0 }) }));
jest.mock("@/presentation/components/layout", () => ({ AppHeader: () => null }));
jest.mock("@/presentation/hooks/useCountryName", () => ({ useCountryName: () => (code: string) => code }));
jest.mock("../RouteMap", () => ({ RouteMap: () => null }));
jest.mock("@/presentation/features/community/CommunityActions", () => ({ CommunityActions: () => null }));
let mockQuery: { isLoading: boolean; isError: boolean; error?: unknown; refetch: jest.Mock } = {
  isLoading: false,
  isError: false,
  refetch: jest.fn(),
};
jest.mock("../useWineRouteDetailViewModel", () => ({
  useWineRouteDetailViewModel: () => ({
    query: mockQuery,
    route: undefined,
    durationMinutes: 0,
    canShare: false,
    share: jest.fn(),
    navigate: jest.fn(),
  }),
}));

it("draws a missing route with the not found illustration and offers going back or exploring routes", () => {
  render(<WineRouteDetailScreen id="missing" />);
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.notFound);
  expect(screen.getByRole("header", { name: "wineRoutes.notFound" })).toBeTruthy();
  fireEvent.press(screen.getByRole("button", { name: "wineRoutes.explore" }));
  expect(mockReplace).toHaveBeenCalledWith("/(app)/(tabs)/routes");
  fireEvent.press(screen.getByRole("button", { name: "common.back" }));
  expect(mockBack).toHaveBeenCalledTimes(1);
});

it("treats a route the API answers 404 as not found, with the explore action, not as a retryable failure", () => {
  mockQuery = { isLoading: false, isError: true, error: { status: 404 }, refetch: jest.fn() };
  render(<WineRouteDetailScreen id="missing" />);
  expect(screen.getByRole("header", { name: "wineRoutes.notFound" })).toBeTruthy();
  expect(screen.queryByText("common.retry")).toBeNull();
  fireEvent.press(screen.getByRole("button", { name: "wineRoutes.explore" }));
  expect(mockReplace).toHaveBeenCalledWith("/(app)/(tabs)/routes");
});

it("keeps the retry for a route that failed to load", () => {
  const refetch = jest.fn();
  mockQuery = { isLoading: false, isError: true, error: { code: "NETWORK_ERROR" }, refetch };
  render(<WineRouteDetailScreen id="route-1" />);
  expect(screen.queryByText("wineRoutes.notFound")).toBeNull();
  fireEvent.press(screen.getByText("common.retry"));
  expect(refetch).toHaveBeenCalledTimes(1);
});
