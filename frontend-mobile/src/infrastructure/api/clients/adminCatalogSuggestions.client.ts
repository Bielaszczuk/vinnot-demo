/**
 * Admin catalog suggestions API client (#563): the pending queue (oldest first) and the approve and reject actions.
 * @architecture: Capa 4 — Infraestructura HTTP
 */
import { http } from "@/infrastructure/api/http";
import type {
  ApproveWineCatalogSuggestionRequestDto,
  WineCatalogSuggestionDto,
  WineCatalogSuggestionListParamsDto,
} from "@/infrastructure/api/dto/adminCatalogSuggestions.dto";
import { normalizePaginated, type PaginatedSlice } from "./pagination";

const SUGGESTIONS = "/admin/wine-catalog-suggestions";

function suggestionPath(id: string): string {
  return `${SUGGESTIONS}/${encodeURIComponent(id)}`;
}

export const adminCatalogSuggestionsClient = {
  async list(params: WineCatalogSuggestionListParamsDto): Promise<PaginatedSlice<WineCatalogSuggestionDto>> {
    const response = await http.get<Record<string, unknown>>(SUGGESTIONS, { params });
    return normalizePaginated<WineCatalogSuggestionDto>(response.data);
  },
  async approve(id: string, body?: ApproveWineCatalogSuggestionRequestDto): Promise<WineCatalogSuggestionDto> {
    const path = `${suggestionPath(id)}/approve`;
    const response = body
      ? await http.post<WineCatalogSuggestionDto>(path, body)
      : await http.post<WineCatalogSuggestionDto>(path);
    return response.data;
  },
  async reject(id: string): Promise<WineCatalogSuggestionDto> {
    return (await http.post<WineCatalogSuggestionDto>(`${suggestionPath(id)}/reject`)).data;
  },
};
