import http from '@infrastructure/http/http'
import { normalizePaginated, type PaginatedSlice } from '@api/clients/pagination'
import type {
  ApproveWineCatalogSuggestionRequestDto,
  WineCatalogSuggestionDto,
} from '@api/dto/adminCatalogSuggestions.dto'

const SUGGESTIONS = '/admin/wine-catalog-suggestions'

/** Admin review of AI catalog suggestions (#563): pending only, oldest first. */
export const adminCatalogSuggestionsClient = {
  async listPending(page: number, size: number): Promise<PaginatedSlice<WineCatalogSuggestionDto>> {
    const res = await http.get(SUGGESTIONS, { params: { page, size } })
    return normalizePaginated<WineCatalogSuggestionDto>(res.data)
  },

  /** Without a `catalogId` no body is sent: the backend keeps the catalog match (or applies the grapes). */
  async approve(id: string, catalogId: string | null): Promise<WineCatalogSuggestionDto> {
    const body: ApproveWineCatalogSuggestionRequestDto | undefined = catalogId ? { catalogId } : undefined
    const res = await http.post<WineCatalogSuggestionDto>(`${SUGGESTIONS}/${encodeURIComponent(id)}/approve`, body)
    return res.data
  },

  async reject(id: string): Promise<WineCatalogSuggestionDto> {
    const res = await http.post<WineCatalogSuggestionDto>(`${SUGGESTIONS}/${encodeURIComponent(id)}/reject`)
    return res.data
  },
}
