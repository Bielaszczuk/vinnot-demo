import type { AdminWine, AdminWinePayload } from '@domain/admin/admin.types'

export const ADMIN_WINES_PAGE_SIZE = 20

export type AdminWineScores = {
  bodyScore: number | null
  tanninScore: number | null
  sweetnessScore: number | null
  acidityScore: number | null
}

export function createEmptyWineDraft(): Partial<AdminWine> {
  return {
    wineType: 'RED',
    isFeatured: false,
    isActive: true,
    grapes: [],
    allergens: [],
    priceMin: null,
    priceMax: null,
    descriptionEs: null,
    descriptionEn: null,
  }
}

export function createWineScores(wine: Partial<AdminWine>): AdminWineScores {
  return {
    bodyScore: wine.bodyScore ?? null,
    tanninScore: wine.tanninScore ?? null,
    sweetnessScore: wine.sweetnessScore ?? null,
    acidityScore: wine.acidityScore ?? null,
  }
}

/**
 * A new optional catalog field (#568) is sent when it has a value, and as null only to clear a stored value; an edit
 * that never touched it leaves it out, so the backend keeps what it has.
 */
function optionalCatalogValue<T>(value: T | null | undefined, stored: T | null | undefined): T | null | undefined {
  return value ?? (stored != null ? null : undefined)
}

/**
 * The composition is sent when a grape has a percent, or when the wine already stores one (so the grapes and the
 * composition stay in step); without grapes a stored composition is cleared.
 */
function grapeCompositionPayload(
  composition: AdminWine['grapeComposition'],
  stored: AdminWine['grapeComposition'],
): AdminWinePayload['grapeComposition'] {
  const shares = composition ?? []
  const hasStored = (stored?.length ?? 0) > 0
  if (shares.some((share) => share.percent != null) || (hasStored && shares.length > 0)) return shares
  return hasStored ? null : undefined
}

/** `stored` is the wine as loaded for editing (empty on create): it decides which new optional fields to send. */
export function buildAdminWinePayload(
  editingWine: Partial<AdminWine>,
  editingScores: AdminWineScores,
  stored: Partial<AdminWine> = {},
): AdminWinePayload {
  return {
    name: editingWine.name ?? '',
    wineType: editingWine.wineType || 'RED',
    wineryId: editingWine.wineryId ?? '',
    vintage: editingWine.vintage ?? null,
    style: editingWine.style || null,
    grapes: editingWine.grapes || [],
    allergens: editingWine.allergens || [],
    alcoholContent: editingWine.alcoholContent ?? null,
    descriptionEn: editingWine.descriptionEn || null,
    descriptionEs: editingWine.descriptionEs || null,
    imageUrl: editingWine.imageUrl || null,
    priceMin: editingWine.priceMin ?? null,
    priceMax: editingWine.priceMax ?? null,
    isFeatured: editingWine.isFeatured || false,
    isActive: editingWine.isActive !== undefined ? editingWine.isActive : true,
    ...{
      acidityScore: editingScores.acidityScore,
      tanninScore: editingScores.tanninScore,
      bodyScore: editingScores.bodyScore,
      sweetnessScore: editingScores.sweetnessScore,
    },
    grapeComposition: grapeCompositionPayload(editingWine.grapeComposition, stored.grapeComposition),
    vineyardAltitudeMinMeters: optionalCatalogValue(editingWine.vineyardAltitudeMinMeters, stored.vineyardAltitudeMinMeters),
    vineyardAltitudeMaxMeters: optionalCatalogValue(editingWine.vineyardAltitudeMaxMeters, stored.vineyardAltitudeMaxMeters),
  }
}
