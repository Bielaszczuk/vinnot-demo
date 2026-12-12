/** Backend contracts of `/admin/wine-catalog-suggestions` (#563, #568). */

export interface CatalogMatchDto {
  id: string
  name: string
}

export interface GrapeShareDto {
  grape: string
  percent: number | null
}

export interface AltitudeRangeDto {
  minMeters: number
  maxMeters: number
}

/** A web page the backend fetched and found to state the wine and the proposed value. */
export interface CatalogSuggestionSourceDto {
  url: string
  title: string | null
}

export interface WineCatalogSuggestionDto {
  id: string
  wineId: string
  wineName: string
  wineryName: string | null
  field: 'GRAPES' | 'REGION' | 'COUNTRY' | 'ALTITUDE'
  proposedValue: string
  proposedValues: string[]
  confidence: 'HIGH' | 'MEDIUM'
  status: 'PENDING' | 'APPROVED' | 'REJECTED'
  catalogMatch: CatalogMatchDto | null
  createdAt: string
  reviewedAt: string | null
  /** GRAPES: every grape with its percent when a source states it. */
  proposedComposition: GrapeShareDto[] | null
  /** ALTITUDE: the vineyard altitude; a single value has min = max. */
  proposedAltitude: AltitudeRangeDto | null
  /** Always at least one verified source. */
  sources: CatalogSuggestionSourceDto[]
}

/** Body of `POST /{id}/approve`; `catalogId` picks or overrides the catalog region or country. */
export interface ApproveWineCatalogSuggestionRequestDto {
  catalogId: string
}
