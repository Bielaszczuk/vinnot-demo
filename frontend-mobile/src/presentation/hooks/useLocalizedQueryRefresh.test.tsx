import { configureStore } from "@reduxjs/toolkit";
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, jest } from "@jest/globals";
import { createElement, type PropsWithChildren } from "react";
import { Provider } from "react-redux";
import { act, renderHook } from "@testing-library/react-native";
import { executeQueryOperation, type QueryRequest } from "@/application/operations";
import { appApi } from "@/presentation/store/api";
import i18n from "@/shared/i18n";
import { useLocalizedQueryRefresh } from "./useLocalizedQueryRefresh";

jest.mock("@/application/operations", () => ({
  ...jest.requireActual<typeof import("@/application/operations/types")>("@/application/operations/types"),
  executeMutationOperation: jest.fn(),
  executeQueryOperation: jest.fn(),
}));

describe("useLocalizedQueryRefresh", () => {
  const previous = i18n.language;
  beforeAll(async () => {
    await i18n.changeLanguage("es-AR");
  });
  afterAll(async () => {
    await i18n.changeLanguage(previous);
  });
  // RTK Query batches subscription updates and schedules cache removal with timers.
  beforeEach(() => {
    jest.useFakeTimers();
  });
  afterEach(async () => {
    jest.runOnlyPendingTimers();
    jest.useRealTimers();
    jest.clearAllMocks();
    await i18n.changeLanguage("es-AR");
  });

  async function cachedStore(requests: QueryRequest[]) {
    const store = configureStore({
      reducer: { [appApi.reducerPath]: appApi.reducer },
      middleware: (gdm) => gdm().concat(appApi.middleware),
    });
    jest.mocked(executeQueryOperation).mockResolvedValue({});
    const queries = requests.map((request) => store.dispatch(appApi.endpoints.executeQuery.initiate(request)));
    await Promise.all(queries);
    jest.mocked(executeQueryOperation).mockClear();
    const wrapper = ({ children }: PropsWithChildren) => createElement(Provider, { store, children });
    const release = () => {
      queries.forEach((query) => query.unsubscribe());
      store.dispatch(appApi.util.resetApiState());
    };
    return { store, wrapper, release };
  }

  async function refetchedKeys(store: Awaited<ReturnType<typeof cachedStore>>["store"]) {
    await Promise.all(store.dispatch(appApi.util.getRunningQueriesThunk()));
    return jest.mocked(executeQueryOperation).mock.calls.map(([request]) => request.key).sort();
  }

  const mySubmissions: QueryRequest = { key: "wine.submissions", params: { page: 0, pageSize: 20 } };
  const adminQueue: QueryRequest = { key: "admin.submissions", params: { page: 0, size: 20 } };
  const adminDetail: QueryRequest = { key: "admin.submission.detail", params: { id: "submission-1" } };
  const wineList: QueryRequest = { key: "wine.list", params: { page: 0 } };

  it("refetches the queries the backend localizes from the app language when the language changes, and nothing else", async () => {
    const { store, wrapper, release } = await cachedStore([mySubmissions, adminQueue, adminDetail, wineList]);
    try {
      // The HTTP client reads Accept-Language from the shared instance when each request starts.
      const requestLanguages: (string | undefined)[] = [];
      jest.mocked(executeQueryOperation).mockImplementation(async () => {
        requestLanguages.push(i18n.resolvedLanguage);
        return {};
      });
      renderHook(() => useLocalizedQueryRefresh(), { wrapper });
      await act(async () => {
        await i18n.changeLanguage("en-US");
      });
      expect(await refetchedKeys(store)).toEqual(["admin.submission.detail", "admin.submissions", "wine.submissions"]);
      expect(requestLanguages).toEqual(["en-US", "en-US", "en-US"]);
    } finally {
      release();
    }
  });

  it("keeps the cache when the language is set again without changing", async () => {
    const { store, wrapper, release } = await cachedStore([mySubmissions, adminQueue]);
    try {
      renderHook(() => useLocalizedQueryRefresh(), { wrapper });
      await act(async () => {
        await i18n.changeLanguage("es-AR");
      });
      expect(await refetchedKeys(store)).toEqual([]);
    } finally {
      release();
    }
  });

  it("stops listening once unmounted", async () => {
    const { store, wrapper, release } = await cachedStore([mySubmissions]);
    try {
      const view = renderHook(() => useLocalizedQueryRefresh(), { wrapper });
      view.unmount();
      await act(async () => {
        await i18n.changeLanguage("en-US");
      });
      expect(await refetchedKeys(store)).toEqual([]);
    } finally {
      release();
    }
  });
});
