import { configureStore } from "@reduxjs/toolkit";
import { act, cleanup, renderHook } from "@testing-library/react-native";
import { createElement, type PropsWithChildren } from "react";
import { Provider } from "react-redux";
import { executeQueryOperation, type QueryRequest } from "@/application/operations";
import type { WineriesResult } from "@/application/services/wineries.service";
import type { WinerySummary } from "@/domain/winery/winery.types";
import { appApi } from "@/presentation/store/api";
import { useWineriesListViewModel } from "../useWineriesListViewModel";

jest.mock("@/application/operations", () => ({
  ...jest.requireActual("@/application/operations/types"),
  executeQueryOperation: jest.fn(),
  executeMutationOperation: jest.fn(),
}));

function winery(id: string): WinerySummary {
  return { id, name: id } as WinerySummary;
}
function page(index: number, ids: string[], hasNext = true): WineriesResult {
  return {
    wineries: ids.map(winery),
    pagination: {
      pageNumber: index,
      pageSize: 20,
      totalItems: 60,
      totalPages: 3,
      hasNext,
      hasPrevious: index > 0,
    },
  };
}
type Pending = {
  request: QueryRequest;
  resolve: (value: unknown) => void;
  reject: (error: Error) => void;
};
let pending: Pending[];
let stores: ReturnType<typeof makeStore>[];
function makeStore() {
  return configureStore({
    reducer: { [appApi.reducerPath]: appApi.reducer },
    middleware: (gdm) => gdm().concat(appApi.middleware),
  });
}
function mount() {
  const store = makeStore();
  stores.push(store);
  const wrapper = ({ children }: PropsWithChildren) => createElement(Provider, { store, children });
  return { ...renderHook(useWineriesListViewModel, { wrapper }), store };
}
function requestAt(index: number): Pending {
  const request = pending[index];
  if (!request) throw new Error(`Missing winery request ${index}`);
  return request;
}
async function respond(index: number, value: WineriesResult) {
  await act(async () => {
    requestAt(index).resolve(value);
    await jest.advanceTimersByTimeAsync(0);
  });
}
async function fail(index: number) {
  await act(async () => {
    requestAt(index).reject(new Error("offline"));
    await jest.advanceTimersByTimeAsync(0);
  });
}
const ids = (items: WinerySummary[]) => items.map((item) => item.id);

beforeEach(() => {
  jest.useFakeTimers();
  pending = [];
  stores = [];
  jest
    .mocked(executeQueryOperation)
    .mockImplementation((request) =>
      request.key === "winery.list"
        ? new Promise((resolve, reject) => pending.push({ request, resolve, reject }))
        : Promise.resolve([]),
    );
});
afterEach(() => {
  cleanup();
  stores.forEach((store) => store.dispatch(appApi.util.resetApiState()));
  jest.runOnlyPendingTimers();
  jest.useRealTimers();
  jest.clearAllMocks();
});

it("keeps page zero once while page one is delayed, then appends only page one", async () => {
  const { result } = mount();
  await respond(0, page(0, ["a"]));
  act(() => result.current.loadMore());
  expect(ids(result.current.wineries)).toEqual(["a"]);
  await respond(1, page(1, ["b"]));
  expect(ids(result.current.wineries)).toEqual(["a", "b"]);
});

it("replaces a refetched page instead of duplicating it on app focus", async () => {
  const { result, store } = mount();
  await respond(0, page(0, ["a"]));
  act(() => result.current.loadMore());
  await respond(1, page(1, ["b"]));
  act(() => {
    store.dispatch(appApi.internalActions.onFocus());
  });
  await respond(2, page(1, ["b", "c"]));
  expect(ids(result.current.wineries)).toEqual(["a", "b", "c"]);
});

it("deduplicates overlapping pages by ID and stops at the last page", async () => {
  const { result } = mount();
  await respond(0, page(0, ["a", "b"]));
  act(() => result.current.loadMore());
  await respond(1, page(1, ["b", "c"], false));
  expect(ids(result.current.wineries)).toEqual(["a", "b", "c"]);
  act(() => result.current.loadMore());
  expect(pending).toHaveLength(2);
});

it("keeps loaded results on a failed load-more and retries that page instead of skipping it", async () => {
  const { result } = mount();
  await respond(0, page(0, ["a"]));
  act(() => result.current.loadMore());
  await fail(1);
  expect(result.current.isError).toBe(true);
  expect(ids(result.current.wineries)).toEqual(["a"]);
  act(() => result.current.loadMore());
  expect(pending).toHaveLength(2);
  act(() => result.current.retry());
  expect(requestAt(2).request.params?.page).toBe(1);
  await respond(2, page(1, ["b"]));
  expect(result.current.isError).toBe(false);
  expect(ids(result.current.wineries)).toEqual(["a", "b"]);
});

it("retries an initial failure through the same first page", async () => {
  const { result } = mount();
  expect(result.current.isLoading).toBe(true);
  await fail(0);
  expect(result.current.isError).toBe(true);
  expect(result.current.wineries).toEqual([]);
  act(() => result.current.retry());
  expect(requestAt(1).request.params?.page).toBe(0);
  await respond(1, page(0, ["a"], false));
  expect(result.current.isError).toBe(false);
  expect(ids(result.current.wineries)).toEqual(["a"]);
});

it("refreshes page zero and replaces the accumulated pages on success", async () => {
  const { result } = mount();
  await respond(0, page(0, ["a"]));
  act(() => result.current.loadMore());
  await respond(1, page(1, ["b"]));
  act(() => {
    result.current.refresh();
    result.current.refresh();
  });
  expect(pending).toHaveLength(3);
  expect(requestAt(2).request.params?.page).toBe(0);
  expect(result.current.isRefreshing).toBe(true);
  expect(ids(result.current.wineries)).toEqual(["a", "b"]);
  await respond(2, page(0, ["fresh"]));
  expect(ids(result.current.wineries)).toEqual(["fresh"]);
  expect(result.current.page).toBe(0);
  expect(result.current.isRefreshing).toBe(false);
});

it("keeps the 350 ms search debounce and restarts at page zero without the old page", async () => {
  const { result } = mount();
  await respond(0, page(0, ["a"]));
  act(() => result.current.loadMore());
  await respond(1, page(1, ["b"]));
  act(() => result.current.setSearch("  zuccardi  "));
  await act(async () => {
    await jest.advanceTimersByTimeAsync(349);
  });
  expect(pending).toHaveLength(2);
  await act(async () => {
    await jest.advanceTimersByTimeAsync(1);
  });
  expect(result.current.wineries).toEqual([]);
  expect(pending.slice(2).map(({ request }) => request.params)).toEqual([
    { filter: { search: "zuccardi" }, page: 0, pageSize: 20 },
  ]);
  await respond(2, page(0, ["zuccardi"], false));
  expect(ids(result.current.wineries)).toEqual(["zuccardi"]);
});
