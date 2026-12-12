import { configureStore } from "@reduxjs/toolkit";
import { afterEach, beforeEach, describe, expect, it, jest } from "@jest/globals";
import { createElement, type PropsWithChildren } from "react";
import { Provider } from "react-redux";
import { act, renderHook } from "@testing-library/react-native";
import { executeQueryOperation } from "@/application/operations";
import { appApi } from "@/presentation/store/api";
import { useRefetchWineReviews } from "./useWines";

jest.mock("@/application/operations", () => ({
  ...jest.requireActual<typeof import("@/application/operations/types")>("@/application/operations/types"),
  executeMutationOperation: jest.fn(),
  executeQueryOperation: jest.fn(),
}));
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: "es-AR" } }) }));

describe("useRefetchWineReviews", () => {
  // RTK Query batches subscription updates and schedules cache removal with timers; fake timers
  // keep them inside the test so none fires after Jest tears the environment down.
  beforeEach(() => {
    jest.useFakeTimers();
  });
  afterEach(() => {
    jest.runOnlyPendingTimers();
    jest.useRealTimers();
    jest.clearAllMocks();
  });

  it("refetches the wine's review pages and own-review status, a failed one included, and nothing else", async () => {
    const store = configureStore({ reducer: { [appApi.reducerPath]: appApi.reducer }, middleware: (gdm) => gdm().concat(appApi.middleware) });
    const wrapper = ({ children }: PropsWithChildren) => createElement(Provider, { store, children });
    const page = { key: "wine.reviews" as const, params: { id: "wine-1", query: { page: 0 } } };
    const mine = { key: "wine.myReviewStatus" as const, params: { id: "wine-1" } };
    const otherWine = { key: "wine.reviews" as const, params: { id: "wine-2", query: { page: 0 } } };
    const detail = { key: "wine.detail" as const, params: { id: "wine-1" } };
    jest.mocked(executeQueryOperation).mockImplementation(async (request) => {
      if (request.key === "wine.myReviewStatus") throw Object.assign(new Error("down"), { status: 503 });
      return {};
    });
    const queries = [page, mine, otherWine, detail].map((request) => store.dispatch(appApi.endpoints.executeQuery.initiate(request)));
    try {
      await Promise.all(queries);
      jest.mocked(executeQueryOperation).mockClear().mockResolvedValue({});
      const { result } = renderHook(() => useRefetchWineReviews(), { wrapper });

      await act(async () => {
        result.current("wine-1");
        await Promise.all(store.dispatch(appApi.util.getRunningQueriesThunk()));
      });

      expect(jest.mocked(executeQueryOperation).mock.calls.map(([request]) => request.key).sort())
        .toEqual(["wine.myReviewStatus", "wine.reviews"]);
      expect(jest.mocked(executeQueryOperation).mock.calls.every(([request]) => request.params?.id === "wine-1")).toBe(true);
    } finally {
      queries.forEach((query) => query.unsubscribe());
      store.dispatch(appApi.util.resetApiState());
    }
  });
});
