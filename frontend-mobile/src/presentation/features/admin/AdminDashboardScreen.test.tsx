import { act, fireEvent, render } from "@testing-library/react-native";
import { RefreshControl } from "react-native";
import { AdminDashboardScreen } from "./AdminDashboardScreen";

const mockPush = jest.fn();
const mockRefetch = jest.fn();
let mockIsAdmin = true;
let mockStats: Record<string, number | null> | undefined;

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: "es" } }) }));
jest.mock("expo-router", () => ({ useRouter: () => ({ push: mockPush, back: jest.fn() }) }));
jest.mock("react-native-safe-area-context", () => ({ useSafeAreaInsets: () => ({ top: 0, bottom: 0 }) }));
jest.mock("@/presentation/components/layout", () => ({ AppHeader: () => null }));
jest.mock("@/presentation/features/community/CommunityOverview", () => {
  const { Text } = jest.requireActual<typeof import("react-native")>("react-native");
  return { ModerationShortcuts: () => <Text>moderation-workload-panel</Text> };
});
jest.mock("./AdminPageHero", () => ({ AdminPageHero: () => null }));
jest.mock("@/presentation/hooks/queries/admin", () => ({
  useAdminStats: () => ({ data: mockStats, isLoading: false, isError: false, refetch: mockRefetch }),
}));
jest.mock("@/presentation/hooks/useAuth", () => ({
  useAuth: () => ({ hasRole: (role: string) => (role === "ROLE_ADMIN" ? mockIsAdmin : true) }),
}));

beforeEach(() => {
  jest.clearAllMocks();
  mockIsAdmin = true;
  mockStats = undefined;
});

it("offers the notifications section to administrators", () => {
  const view = render(<AdminDashboardScreen />);

  fireEvent.press(view.getByText("admin.actions.manageNotifications"));

  expect(view.getByText("admin.actions.manageNotificationsDesc")).toBeTruthy();
  expect(mockPush).toHaveBeenCalledWith("/(app)/admin/notifications");
});

it("hides the administrator-only sections from moderators", () => {
  mockIsAdmin = false;
  const view = render(<AdminDashboardScreen />);

  expect(view.queryByText("admin.actions.manageNotifications")).toBeNull();
  expect(view.queryByText("admin.actions.manageUsers")).toBeNull();
  expect(view.getByText("admin.actions.moderateReviews")).toBeTruthy();
});

it("offers the social posts module to administrators only", () => {
  const view = render(<AdminDashboardScreen />);

  fireEvent.press(view.getByText("admin.actions.manageSocialPosts"));

  expect(view.getByText("admin.actions.manageSocialPostsDesc")).toBeTruthy();
  expect(mockPush).toHaveBeenCalledWith("/(app)/admin/social-posts");

  mockIsAdmin = false;
  view.rerender(<AdminDashboardScreen />);
  expect(view.queryByText("admin.actions.manageSocialPosts")).toBeNull();
});

it("opens the moderation workload from a quick action instead of showing it at the top", () => {
  for (const admin of [true, false]) {
    mockIsAdmin = admin;
    mockPush.mockClear();
    const view = render(<AdminDashboardScreen />);

    expect(view.queryByText("moderation-workload-panel")).toBeNull();
    fireEvent.press(view.getByText("admin.actions.moderation"));
    expect(view.getByText("admin.actions.moderationDesc")).toBeTruthy();
    expect(mockPush).toHaveBeenCalledWith("/(app)/admin/community");
    view.unmount();
  }
});

it("refreshes the counts when the administrator pulls the dashboard down", async () => {
  const view = render(<AdminDashboardScreen />);
  await act(async () => view.UNSAFE_getByType(RefreshControl).props.onRefresh());
  expect(mockRefetch).toHaveBeenCalledTimes(1);
  expect(view.UNSAFE_getByType(RefreshControl).props.refreshing).toBe(false);
});

it("hides the member counts the server withholds instead of showing zero", () => {
  mockStats = { users: null, activeUsers: null, wines: 4, wineries: 3, events: 7, routes: 2, reviews: 22,
    publishedEvents: 5, publishedRoutes: null };
  const view = render(<AdminDashboardScreen />);
  expect(view.queryByText("admin.stats.users")).toBeNull();
  expect(view.queryByText("admin.stats.activeUsers")).toBeNull();
  expect(view.getByText("admin.stats.wines")).toBeTruthy();
  expect(view.getByText("admin.stats.publishedEvents")).toBeTruthy();
});

it("offers the catalog suggestions review next to the wine submissions, to moderators too", () => {
  for (const admin of [true, false]) {
    mockIsAdmin = admin;
    mockPush.mockClear();
    const view = render(<AdminDashboardScreen />);

    expect(view.getByText("admin.catalogSuggestions.subtitle")).toBeTruthy();
    fireEvent.press(view.getByText("admin.catalogSuggestions.title"));

    expect(mockPush).toHaveBeenCalledWith("/(app)/admin/catalog-suggestions");
    view.unmount();
  }
});
