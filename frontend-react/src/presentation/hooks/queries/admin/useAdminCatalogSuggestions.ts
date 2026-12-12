/**
 * Admin review of AI catalog suggestions (#563): the pending queue and the approve or reject decision.
 */
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { AdminPaginatedResult } from '@domain/admin/admin.types'
import type { CatalogSuggestion } from '@domain/admin/catalogSuggestion'
import { adminCatalogSuggestionsService } from '@services/adminCatalogSuggestions.service'
import { queryKeys } from '@hooks/queries/queryKeys'

export interface CatalogSuggestionDecisionInput {
  id: string
  decision: 'APPROVE' | 'REJECT'
  /** The chosen catalog region or country of an approval; null keeps the match. Ignored on reject. */
  catalogId: string | null
}

export function useAdminCatalogSuggestions(page: number, size: number) {
  return useQuery<AdminPaginatedResult<CatalogSuggestion>>({
    queryKey: queryKeys.admin.catalogSuggestions.list({ page, size }),
    queryFn: () => adminCatalogSuggestionsService.listPending(page, size),
    placeholderData: keepPreviousData,
  })
}

export function useDecideAdminCatalogSuggestion() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, decision, catalogId }: CatalogSuggestionDecisionInput) =>
      decision === 'APPROVE'
        ? adminCatalogSuggestionsService.approve(id, catalogId)
        : adminCatalogSuggestionsService.reject(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.admin.catalogSuggestions.all() })
      // An approval changes the wine's grapes, region or country.
      queryClient.invalidateQueries({ queryKey: queryKeys.wines.all })
      queryClient.invalidateQueries({ queryKey: queryKeys.admin.wines.all() })
    },
  })
}
