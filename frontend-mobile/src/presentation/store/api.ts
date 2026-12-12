import { createApi, fakeBaseQuery } from "@reduxjs/toolkit/query/react";
import type { SkipToken } from "@reduxjs/toolkit/query";
import {
  executeMutationOperation,
  executeQueryOperation,
  mutationTags,
  pointsTags,
  queryTags,
  toApiError,
  type ApiError,
  type MutationRequest,
  type QueryRequest,
} from "@/application/operations";

/**
 * React Native has no browser online events and the app has no native network monitor, so
 * the transport itself is the signal: a NETWORK_ERROR marks the API offline, and the next
 * request that gets through marks it online again, which refetches the mounted queries
 * (`refetchOnReconnect`). A query still running is skipped by RTK Query, so it never repeats.
 */
function trackReachability(
  api: { dispatch: (action: unknown) => unknown; getState: () => unknown },
  error?: ApiError,
): void {
  const online = (api.getState() as { appApi?: { config: { online: boolean } } }).appApi?.config.online ?? true;
  if (error?.code === "NETWORK_ERROR") {
    if (online) api.dispatch(appApi.internalActions.onOffline());
  } else if (!error && !online) {
    api.dispatch(appApi.internalActions.onOnline());
  }
}

const REFRESH_ON_NOT_FOUND: ReadonlySet<MutationRequest["key"]> = new Set([
  "social.follow",
  "wine.review.toggleLike",
  "cellar.update",
  "cellar.remove",
]);

export const appApi = createApi({
  reducerPath: "appApi",
  baseQuery: fakeBaseQuery<ApiError>(),
  refetchOnFocus: true,
  refetchOnReconnect: true,
  tagTypes: [
    "Community",
    "Wines",
    "Events",
    "Wineries",
    "WineRoutes",
    "Cellar",
    "User",
    "Admin",
    "Partner",
    "References",
    "WineProfiles",
    "WineReviews",
    "WineComments",
    "WineSubmissions",
    "Points",
    "Social",
  ],
  endpoints: (build) => ({
    executeQuery: build.query<unknown, QueryRequest>({
      queryFn: async (request, api) => {
        try {
          const data = await executeQueryOperation(request);
          trackReachability(api);
          return { data };
        } catch (error) {
          const apiError = toApiError(error);
          trackReachability(api, apiError);
          return { error: apiError };
        }
      },
      // A failed query keeps no tags: writes elsewhere must not keep retrying it (a failing
      // search would run again after every review). Its retry action, focus, reconnect, pull
      // to refresh or new arguments run it again.
      providesTags: (_result, error, arg) => (error ? [] : queryTags(arg.key, arg.params)),
    }),
    executeMutation: build.mutation<unknown, MutationRequest>({
      async onQueryStarted(request, { dispatch, getState, queryFulfilled }): Promise<void> {
        if (request.key !== "community.block") return;
        try {
          await queryFulfilled;
          // A successful block must not leave previously visible content on screen
          // if the subsequent refresh fails. Only clear public social projections.
          for (const cached of appApi.util.selectCachedArgsForQuery(getState(), "executeQuery")) {
            if (cached.key === "wine.reviews") {
              dispatch(appApi.util.updateQueryData("executeQuery", cached, () => ({
                items: [], totalItems: 0, totalPages: 0, page: 0, pageSize: 20,
              })));
            } else if (cached.key === "wine.comments") {
              dispatch(appApi.util.updateQueryData("executeQuery", cached, () => []));
            }
          }
        } catch {
          // Failed blocks preserve the current view; the mutation exposes the error.
        }
      },
      queryFn: async (request, api) => {
        try {
          // Void/204 use cases still need an explicit successful RTK Query result.
          const data = (await executeMutationOperation(request, api.signal)) ?? null;
          trackReachability(api);
          return { data };
        } catch (error) {
          const apiError = toApiError(error);
          trackReachability(api, apiError);
          return { error: apiError };
        }
      },
      invalidatesTags: (_result, error, arg) => {
        // A 404 means what the screen still shows is gone (a profile that blocked you, a review deleted
        // elsewhere, a cellar entry removed on another device): refresh the lists that still show it.
        if (error) return error.status === 404 && REFRESH_ON_NOT_FOUND.has(arg.key) ? mutationTags(arg.key, arg.params) : [];
        return [...mutationTags(arg.key, arg.params), ...pointsTags(arg.key)];
      },
    }),
  }),
});

export const { useExecuteQueryQuery, useLazyExecuteQueryQuery, useExecuteMutationMutation } =
  appApi;

type QueryHookResult = ReturnType<typeof useExecuteQueryQuery>;
type TypedQueryResult<TResult> = Omit<QueryHookResult, "currentData" | "data"> & {
  currentData: TResult | undefined;
  data: TResult | undefined;
};
type TypedQueryListResult<TResult> = Omit<QueryHookResult, "currentData" | "data"> & {
  currentData: TResult[];
  data: TResult[];
};

export function useTypedQuery<TResult>(
  request: QueryRequest | SkipToken,
  options?: { refetchOnMountOrArgChange?: boolean; pollingInterval?: number },
): TypedQueryResult<TResult> {
  const query = useExecuteQueryQuery(request, {
    ...options,
    // A comparison is user-driven, not a background refresh on app focus.
    refetchOnFocus: typeof request === "object" && request.key === "wine.comparison" ? false : undefined,
    refetchOnReconnect: typeof request === "object" && request.key === "wine.comparison" ? false : undefined,
  });
  return {
    ...query,
    currentData: query.currentData as TResult | undefined,
    data: query.data as TResult | undefined,
  };
}

export function useTypedQueryList<TResult>(
  request: QueryRequest | SkipToken,
): TypedQueryListResult<TResult> {
  const query = useExecuteQueryQuery(request);
  return {
    ...query,
    currentData: (query.currentData as TResult[] | undefined) ?? [],
    data: (query.data as TResult[] | undefined) ?? [],
  };
}
