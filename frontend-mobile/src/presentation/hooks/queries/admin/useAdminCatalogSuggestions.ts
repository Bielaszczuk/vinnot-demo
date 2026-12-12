/**
 * Admin catalog suggestion query hooks (#563): the pending queue and the approve and reject decisions, through the
 * shared RTK Query operations. A decision refreshes the queue and the wine through their tags.
 */
import { useTypedQuery } from "@/presentation/store/api";
import { useOperationMutation } from "@/presentation/store/mutationAdapter";
import type { CatalogSuggestion, CatalogSuggestionPage } from "@/domain/admin/catalogSuggestion";

/** `wineId` travels with each decision so the wine it may change is refetched. */
export type CatalogSuggestionDecisionArg = {
  id: string;
  wineId: string;
};

export function useAdminCatalogSuggestions(page: number, size: number) {
  return useTypedQuery<CatalogSuggestionPage>(
    { key: "admin.catalogSuggestions.list", params: { page, size } },
    // Refetched on open: profile generation keeps adding suggestions while the screen is closed.
    { refetchOnMountOrArgChange: true },
  );
}

export function useApproveCatalogSuggestion() {
  return useOperationMutation<CatalogSuggestion, CatalogSuggestionDecisionArg & { catalogId: string | null }>(
    (params) => ({ key: "admin.catalogSuggestions.approve", params }),
  );
}

export function useRejectCatalogSuggestion() {
  return useOperationMutation<CatalogSuggestion, CatalogSuggestionDecisionArg>((params) => ({
    key: "admin.catalogSuggestions.reject",
    params,
  }));
}
