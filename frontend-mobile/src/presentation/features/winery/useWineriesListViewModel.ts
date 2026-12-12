import { useEffect, useMemo, useRef, useState } from "react";
import { useRefreshWineries, useWineries } from "@/presentation/hooks/queries/winery";
import { useDebounce } from "@/presentation/hooks/ui";
import type { WineriesResult } from "@/application/services/wineries.service";
import type { WineryFilter, WinerySummary } from "@/domain/winery/winery.types";

const PAGE_SIZE = 20;

interface WineriesListState {
  key: string;
  page: number;
  pages: Record<number, WineriesResult>;
  isRefreshing: boolean;
  refreshError?: unknown;
}
const initialState = (key: string): WineriesListState => ({
  key,
  page: 0,
  pages: {},
  isRefreshing: false,
});

/**
 * Same coordination as `useWineCatalogPagination`: only the current request's result is accepted,
 * pages are stored by number and merged by winery ID, so a stale or refetched page never repeats
 * and a failed load-more retries that same page.
 */
export function useWineriesListViewModel() {
  const [search, updateSearch] = useState("");
  const debouncedSearch = useDebounce(search, 350);

  const filter = useMemo<WineryFilter | undefined>(
    () => (debouncedSearch.trim() ? { search: debouncedSearch.trim() } : undefined),
    [debouncedSearch],
  );
  const key = JSON.stringify(filter ?? null);
  const [state, updateState] = useState(() => initialState(key));
  // Reset before subscribing, so a new search never requests the previous page number.
  if (state.key !== key) updateState(initialState(key));
  const current = state.key === key ? state : initialState(key);
  const query = useWineries(filter, current.page, PAGE_SIZE);
  const refreshFirstPage = useRefreshWineries();
  const refreshRequest = useRef<object | null>(null);

  useEffect(
    () => () => {
      refreshRequest.current = null;
    },
    [key],
  );

  useEffect(() => {
    const result = query.currentData;
    if (
      !result ||
      query.isFetching ||
      query.isError ||
      current.isRefreshing ||
      result.pagination.pageNumber !== current.page
    )
      return;
    const pageNumber = result.pagination.pageNumber;
    updateState((previous) =>
      previous.key !== key || previous.pages[pageNumber] === result
        ? previous
        : { ...previous, pages: { ...previous.pages, [pageNumber]: result } },
    );
  }, [key, query.currentData, query.isFetching, query.isError, current.page, current.isRefreshing]);

  const wineries = useMemo(() => {
    // Replace repeated pages; preserve server order and a single card per winery ID.
    const byId = new Map<string, WinerySummary>();
    Object.values(state.key === key ? state.pages : {}).forEach((result) => {
      result.wineries.forEach((winery) => byId.set(winery.id, winery));
    });
    return [...byId.values()];
  }, [state.key, state.pages, key]);
  const data = Object.values(current.pages).at(-1);
  const refreshFailed = current.refreshError !== undefined;

  function loadMore() {
    if (
      refreshRequest.current ||
      current.isRefreshing ||
      refreshFailed ||
      query.isFetching ||
      query.isError ||
      !query.currentData?.pagination.hasNext ||
      !current.pages[current.page]
    )
      return;
    updateState((previous) =>
      previous.key === key && previous.page === current.page
        ? { ...previous, page: previous.page + 1 }
        : previous,
    );
  }

  async function refreshFromFirstPage() {
    if (refreshRequest.current) return;
    const request = {};
    refreshRequest.current = request;
    updateState((previous) => ({ ...previous, isRefreshing: true, refreshError: undefined }));
    try {
      const result = await refreshFirstPage(filter, PAGE_SIZE);
      if (refreshRequest.current !== request) return;
      updateState((previous) =>
        previous.key !== key ? previous : { key, page: 0, pages: { 0: result }, isRefreshing: false },
      );
    } catch (error) {
      if (refreshRequest.current !== request) return;
      updateState((previous) =>
        previous.key !== key ? previous : { ...previous, isRefreshing: false, refreshError: error },
      );
    } finally {
      if (refreshRequest.current === request) refreshRequest.current = null;
    }
  }

  function refresh() {
    void refreshFromFirstPage();
  }

  function retry() {
    if (refreshRequest.current || query.isFetching) return;
    if (refreshFailed) {
      refresh();
      return;
    }
    // RTK exposes the retry error; keep every successfully loaded page on failure.
    void query.refetch();
  }

  return {
    search,
    setSearch: updateSearch,
    page: current.page,
    wineries,
    data,
    isLoading: !data && query.isFetching,
    isFetching: query.isFetching || current.isRefreshing,
    isRefreshing: current.isRefreshing,
    isError: refreshFailed || query.isError,
    error: refreshFailed ? current.refreshError : query.error,
    loadMore,
    refresh,
    retry,
  };
}
