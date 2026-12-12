/**
 * Admin catalog suggestions contract (#563, #568): `WineCatalogSuggestionResponse` and the approval body of
 * `/admin/wine-catalog-suggestions`. Every endpoint answers a bare body (no `{ data }` envelope).
 */
export interface WineCatalogSuggestionSourceDto {
  url: string;
  title: string | null;
}

export interface WineCatalogSuggestionDto {
  id: string;
  wineId: string;
  wineName: string;
  wineryName: string | null;
  field: "GRAPES" | "REGION" | "COUNTRY" | "ALTITUDE";
  proposedValue: string;
  proposedValues: string[];
  /** GRAPES: every grape with its share when a verified source states it. */
  proposedComposition: Array<{ grape: string; percent: number | null }> | null;
  /** ALTITUDE: the wine's own vineyard altitude in meters. */
  proposedAltitude: { minMeters: number; maxMeters: number } | null;
  /** The pages the backend fetched and verified; always at least one. */
  sources: WineCatalogSuggestionSourceDto[];
  confidence: "HIGH" | "MEDIUM";
  status: "PENDING" | "APPROVED" | "REJECTED";
  catalogMatch: { id: string; name: string } | null;
  createdAt: string;
  reviewedAt: string | null;
}

export interface WineCatalogSuggestionListParamsDto {
  page: number;
  size: number;
}

/** `catalogId` is the catalog region or country to apply; never sent for grapes or an altitude. */
export interface ApproveWineCatalogSuggestionRequestDto {
  catalogId: string;
}
