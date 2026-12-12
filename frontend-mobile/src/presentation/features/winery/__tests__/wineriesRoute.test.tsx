import type { ReactNode } from "react";
import { fireEvent, render } from "@testing-library/react-native";
import WineriesScreen from "../../../../../app/(app)/wineries/index";

const mockPush = jest.fn();
let mockViewModel: Record<string, unknown>;

jest.mock("expo-router", () => ({ useRouter: () => ({ push: mockPush, back: jest.fn() }) }));
jest.mock("react-native-safe-area-context", () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 0 }),
}));
jest.mock("react-i18next", () => ({
  useTranslation: () => ({
    t: (key: string, options?: { count?: number }) => (options?.count !== undefined ? `${key}:${options.count}` : key),
    i18n: { language: "es-AR" },
  }),
}));
jest.mock("@/presentation/hooks/ui/useFormatters", () => ({
  useFormatters: () => ({ formatNumber: (value: number) => String(value) }),
}));
jest.mock("@/presentation/components/layout", () => ({ AppHeader: () => null }));
jest.mock("@/presentation/features/winery/useWineriesListViewModel", () => ({
  useWineriesListViewModel: () => mockViewModel,
}));
jest.mock("@/presentation/features/winery", () => {
  const React = jest.requireActual<typeof import("react")>("react");
  const { Text } = jest.requireActual<typeof import("react-native")>("react-native");
  return {
    WineryCard: ({ winery }: { winery: { id: string } }) =>
      React.createElement(Text, null, `card ${winery.id}`),
  };
});
jest.mock("@shopify/flash-list", () => {
  const React = jest.requireActual<typeof import("react")>("react");
  return {
    FlashList: ({
      data,
      renderItem,
      ListHeaderComponent,
      ListEmptyComponent,
      ListFooterComponent,
    }: {
      data: { id: string }[];
      renderItem: ({ item }: { item: { id: string } }) => ReactNode;
      ListHeaderComponent?: ReactNode;
      ListEmptyComponent?: ReactNode;
      ListFooterComponent?: ReactNode;
    }) =>
      React.createElement(
        React.Fragment,
        null,
        ListHeaderComponent ?? null,
        data.length ? null : (ListEmptyComponent ?? null),
        ...data.map((item) => React.createElement(React.Fragment, { key: item.id }, renderItem({ item }))),
        ListFooterComponent ?? null,
      ),
  };
});

const retry = jest.fn();
function viewModel(overrides: Record<string, unknown> = {}) {
  return {
    search: "",
    setSearch: jest.fn(),
    page: 0,
    wineries: [],
    data: undefined,
    isLoading: false,
    isFetching: false,
    isRefreshing: false,
    isError: false,
    error: undefined,
    loadMore: jest.fn(),
    refresh: jest.fn(),
    retry,
    ...overrides,
  };
}

beforeEach(() => jest.clearAllMocks());

it("offers a real retry button when the first page fails", () => {
  mockViewModel = viewModel({ isError: true, error: { status: 500 } });
  const screen = render(<WineriesScreen />);
  fireEvent.press(screen.getByRole("button", { name: "common.retry" }));
  expect(retry).toHaveBeenCalledTimes(1);
});

it("keeps loaded wineries and offers retry below them when a later page fails", () => {
  mockViewModel = viewModel({ isError: true, error: { status: 500 }, wineries: [{ id: "a" }] });
  const screen = render(<WineriesScreen />);
  expect(screen.getByText("card a")).toBeTruthy();
  fireEvent.press(screen.getByRole("button", { name: "common.retry" }));
  expect(retry).toHaveBeenCalledTimes(1);
});

it("keeps the illustrated empty state without a retry when a search has no wineries", () => {
  mockViewModel = viewModel({ search: "zzz" });
  const screen = render(<WineriesScreen />);
  expect(screen.getByText("wineries.noWineries")).toBeTruthy();
  expect(screen.queryByRole("button", { name: "common.retry" })).toBeNull();
});

it("counts the wineries with a plural-aware label and drops the count when the first page fails", () => {
  mockViewModel = viewModel({ wineries: [{ id: "a" }], data: { pagination: { totalItems: 1 } } });
  const loaded = render(<WineriesScreen />);
  expect(loaded.getByText("wineries.availableCount:1")).toBeTruthy();
  loaded.unmount();

  mockViewModel = viewModel({ isError: true, error: { status: 500 }, data: { pagination: { totalItems: 500 } } });
  const failed = render(<WineriesScreen />);
  expect(failed.getByText("wineries.loadErrorSubtitle")).toBeTruthy();
  expect(failed.queryByText(/availableCount/)).toBeNull();
});
