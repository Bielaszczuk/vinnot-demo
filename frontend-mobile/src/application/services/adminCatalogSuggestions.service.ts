/**
 * Admin catalog suggestions use cases (#563, #568): the pending queue and the approve and reject decisions. Maps
 * backend DTOs (shares, altitude and verified sources included) to the catalog suggestion domain; an approval carries
 * a catalog choice only when the reviewer made one.
 * @architecture: Capa 3 — Aplicación
 */
import { adminCatalogSuggestionsClient } from "@/infrastructure/api/clients/adminCatalogSuggestions.client";
import type { WineCatalogSuggestionDto } from "@/infrastructure/api/dto/adminCatalogSuggestions.dto";
import type { CatalogSuggestion, CatalogSuggestionPage } from "@/domain/admin/catalogSuggestion";
import { grapeCompositionOrNull } from "@/domain/wine/grapeComposition";

function mapSuggestion(dto: WineCatalogSuggestionDto): CatalogSuggestion {
  return {
    id: dto.id,
    wineId: dto.wineId,
    wineName: dto.wineName,
    wineryName: dto.wineryName ?? null,
    field: dto.field,
    proposedValue: dto.proposedValue,
    proposedValues: dto.proposedValues ?? [],
    proposedComposition: grapeCompositionOrNull(dto.proposedComposition),
    proposedAltitude: dto.proposedAltitude
      ? { minMeters: dto.proposedAltitude.minMeters, maxMeters: dto.proposedAltitude.maxMeters }
      : null,
    sources: (dto.sources ?? []).map((source) => ({ url: source.url, title: source.title?.trim() || null })),
    confidence: dto.confidence,
    status: dto.status,
    catalogMatch: dto.catalogMatch ? { id: dto.catalogMatch.id, name: dto.catalogMatch.name } : null,
    createdAt: dto.createdAt,
    reviewedAt: dto.reviewedAt ?? null,
  };
}

export const adminCatalogSuggestionsService = {
  async list(page: number, size: number): Promise<CatalogSuggestionPage> {
    const slice = await adminCatalogSuggestionsClient.list({ page, size });
    return { items: slice.items.map(mapSuggestion), totalItems: slice.totalItems };
  },
  async approve(id: string, catalogId: string | null): Promise<CatalogSuggestion> {
    return mapSuggestion(await adminCatalogSuggestionsClient.approve(id, catalogId ? { catalogId } : undefined));
  },
  async reject(id: string): Promise<CatalogSuggestion> {
    return mapSuggestion(await adminCatalogSuggestionsClient.reject(id));
  },
};
