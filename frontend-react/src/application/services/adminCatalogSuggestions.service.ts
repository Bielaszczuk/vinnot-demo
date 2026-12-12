import { adminCatalogSuggestionsClient } from '@api/clients/adminCatalogSuggestions.client'
import { isHttpError } from '@infrastructure/http/errors'
import type { AdminPaginatedResult } from '@domain/admin/admin.types'
import {
  CATALOG_SUGGESTION_REFUSALS,
  mapCatalogSuggestionFromRaw,
  type CatalogSuggestion,
  type CatalogSuggestionRefusal,
} from '@domain/admin/catalogSuggestion'

/** The backend refusal behind a failed decision, when the page can explain it. */
export function catalogSuggestionRefusal(error: unknown): CatalogSuggestionRefusal | null {
  if (!isHttpError(error)) return null
  if (error.status === 404) return 'NOT_FOUND'
  return CATALOG_SUGGESTION_REFUSALS.find((code) => code === error.code) ?? null
}

/** Review of AI catalog suggestions (#563): list the pending queue, approve or reject one suggestion. */
export const adminCatalogSuggestionsService = {
  async listPending(page: number, size: number): Promise<AdminPaginatedResult<CatalogSuggestion>> {
    const slice = await adminCatalogSuggestionsClient.listPending(page, size)
    return {
      items: slice.items.flatMap((dto) => {
        const suggestion = mapCatalogSuggestionFromRaw(dto)
        return suggestion ? [suggestion] : []
      }),
      totalItems: slice.totalItems,
    }
  },

  /** `catalogId` is the chosen catalog region or country; null keeps the match (always null for grapes). */
  async approve(id: string, catalogId: string | null): Promise<void> {
    await adminCatalogSuggestionsClient.approve(id, catalogId)
  },

  async reject(id: string): Promise<void> {
    await adminCatalogSuggestionsClient.reject(id)
  },
}
