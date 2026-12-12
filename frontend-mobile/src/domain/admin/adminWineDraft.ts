/**
 * Admin wine draft — the editable shape of a catalog wine, its validation rules and the
 * payload it becomes. Limits mirror CreateWineAdminRequest so the form catches what the
 * backend would reject (grape shares 1..100 adding up to 100 at most, altitude 0..6000 m).
 */
import {
  GRAPE_PERCENT_LIMITS,
  parseAltitudeMeters,
  parseGrapePercent,
  type GrapeShare,
} from "@/domain/wine/grapeComposition";
import type { AdminWine, AdminWinePayload } from "./admin.types";

export const ADMIN_WINE_TYPES = ["RED", "WHITE", "ROSE", "SPARKLING", "DESSERT", "FORTIFIED"] as const;
export const ADMIN_WINE_ALLERGENS = ["SULFITES", "EGG", "MILK", "FISH", "NUTS", "GLUTEN"] as const;
export const ADMIN_WINE_LIMITS = {
  name: 255,
  style: 100,
  description: 20000,
  imageUrl: 500,
  grapes: 50,
  grapeName: 100,
} as const;

export interface AdminWineDraft {
  name: string;
  wineType: string;
  wineryId: string;
  wineryName: string;
  vintage: number | null;
  style: string;
  grapes: string[];
  /** Typed share of each grape by its name; blank means no share. Grapes no longer listed are ignored. */
  grapePercents: Record<string, string>;
  /** Whether the wine already stores a grape composition, which then stays in step with the grapes. */
  hasStoredComposition?: boolean;
  /** Vineyard altitude in meters as typed; one filled end is a single altitude. */
  altitudeMin: string;
  altitudeMax: string;
  allergens: string[];
  alcoholContent: string;
  descriptionEs: string;
  descriptionEn: string;
  imageUrl: string;
  priceMin: string;
  priceMax: string;
  isActive: boolean;
  isFeatured: boolean;
  acidityScore: number | null;
  tanninScore: number | null;
  bodyScore: number | null;
  sweetnessScore: number | null;
}

export type AdminWineDraftErrorCode =
  | "nameRequired"
  | "nameTooLong"
  | "wineryRequired"
  | "styleTooLong"
  | "alcoholInvalid"
  | "priceInvalid"
  | "priceRange"
  | "imageUrlTooLong"
  | "tooManyGrapes"
  | "grapePercentInvalid"
  | "grapePercentTotal"
  | "altitudeInvalid"
  | "altitudeRange";

export type AdminWineDraftError = { field: keyof AdminWineDraft; code: AdminWineDraftErrorCode };

/** Form sections of the wine sheet; validation errors open the section that holds them. */
export type AdminWineSection = "general" | "composition" | "descriptions" | "media" | "taste";

export function adminWineSection(field: string): AdminWineSection {
  if (["grapes", "grapePercents", "altitudeMin", "altitudeMax", "allergens"].includes(field)) return "composition";
  if (field.startsWith("description")) return "descriptions";
  if (["imageUrl", "priceMin", "priceMax"].includes(field)) return "media";
  if (field.endsWith("Score")) return "taste";
  return "general";
}

export function toAdminWineDraft(wine?: AdminWine | null): AdminWineDraft {
  return {
    name: wine?.name ?? "",
    wineType: wine?.wineType ?? "RED",
    wineryId: wine?.wineryId ?? "",
    wineryName: wine?.wineryName ?? "",
    vintage: wine?.vintage ?? null,
    style: wine?.style ?? "",
    grapes: wine?.grapes ?? [],
    grapePercents: Object.fromEntries(
      (wine?.grapeComposition ?? []).flatMap(({ grape, percent }) => (percent != null ? [[grape, String(percent)]] : [])),
    ),
    hasStoredComposition: (wine?.grapeComposition?.length ?? 0) > 0,
    altitudeMin: wine?.vineyardAltitudeMinMeters != null ? String(wine.vineyardAltitudeMinMeters) : "",
    altitudeMax: wine?.vineyardAltitudeMaxMeters != null ? String(wine.vineyardAltitudeMaxMeters) : "",
    allergens: wine?.allergens ?? [],
    alcoholContent: wine?.alcoholContent != null ? String(wine.alcoholContent) : "",
    descriptionEs: wine?.descriptionEs ?? "",
    descriptionEn: wine?.descriptionEn ?? "",
    imageUrl: wine?.imageUrl ?? "",
    priceMin: wine?.priceMin != null ? String(wine.priceMin) : "",
    priceMax: wine?.priceMax != null ? String(wine.priceMax) : "",
    isActive: wine?.isActive ?? true,
    isFeatured: wine?.isFeatured ?? false,
    acidityScore: wine?.acidityScore ?? null,
    tanninScore: wine?.tanninScore ?? null,
    bodyScore: wine?.bodyScore ?? null,
    sweetnessScore: wine?.sweetnessScore ?? null,
  };
}

/** Parses an optional decimal typed with a dot or a comma; blank is null, garbage is NaN. */
export function parseOptionalDecimal(value: string): number | null {
  const trimmed = value.trim();
  if (!trimmed) return null;
  return Number(trimmed.replace(",", "."));
}

function numberOrNull(value: string): number | null {
  const parsed = parseOptionalDecimal(value);
  return parsed != null && Number.isFinite(parsed) ? parsed : null;
}

/** The typed share of each listed grape, in grape order: a number, null when blank, NaN when invalid. */
function grapeShares(draft: AdminWineDraft): Array<{ grape: string; percent: number | null }> {
  return draft.grapes.map((grape) => ({ grape, percent: parseGrapePercent(draft.grapePercents[grape] ?? "") }));
}

function validateGrapeShares(draft: AdminWineDraft): AdminWineDraftError | null {
  const percents = grapeShares(draft).flatMap(({ percent }) => (percent != null ? [percent] : []));
  if (percents.some(Number.isNaN)) return { field: "grapePercents", code: "grapePercentInvalid" };
  const total = percents.reduce((sum, percent) => sum + percent, 0);
  return total > GRAPE_PERCENT_LIMITS.total ? { field: "grapePercents", code: "grapePercentTotal" } : null;
}

function validateAltitude(draft: AdminWineDraft): AdminWineDraftError[] {
  const errors: AdminWineDraftError[] = [];
  const [min, max] = (["altitudeMin", "altitudeMax"] as const).map((field) => {
    const meters = parseAltitudeMeters(draft[field]);
    if (meters != null && Number.isNaN(meters)) errors.push({ field, code: "altitudeInvalid" });
    return meters;
  });
  if (!errors.length && min != null && max != null && min > max) errors.push({ field: "altitudeMax", code: "altitudeRange" });
  return errors;
}

export function validateAdminWineDraft(draft: AdminWineDraft): AdminWineDraftError[] {
  const errors: AdminWineDraftError[] = [];
  const name = draft.name.trim();
  if (!name) errors.push({ field: "name", code: "nameRequired" });
  else if (name.length > ADMIN_WINE_LIMITS.name) errors.push({ field: "name", code: "nameTooLong" });
  if (!draft.wineryId) errors.push({ field: "wineryId", code: "wineryRequired" });
  if (draft.style.trim().length > ADMIN_WINE_LIMITS.style) errors.push({ field: "style", code: "styleTooLong" });
  if (draft.grapes.length > ADMIN_WINE_LIMITS.grapes) errors.push({ field: "grapes", code: "tooManyGrapes" });
  const shareError = validateGrapeShares(draft);
  if (shareError) errors.push(shareError);
  errors.push(...validateAltitude(draft));
  const alcohol = parseOptionalDecimal(draft.alcoholContent);
  if (alcohol != null && !(Number.isFinite(alcohol) && alcohol >= 0 && alcohol <= 100))
    errors.push({ field: "alcoholContent", code: "alcoholInvalid" });
  const prices = (["priceMin", "priceMax"] as const).map((field) => {
    const price = parseOptionalDecimal(draft[field]);
    const valid = price == null || (Number.isFinite(price) && price >= 0);
    if (!valid) errors.push({ field, code: "priceInvalid" });
    return valid ? price : null;
  });
  const [min, max] = prices;
  if (min != null && max != null && min > max) errors.push({ field: "priceMax", code: "priceRange" });
  if (draft.imageUrl.trim().length > ADMIN_WINE_LIMITS.imageUrl)
    errors.push({ field: "imageUrl", code: "imageUrlTooLong" });
  return errors;
}

/**
 * Every listed grape with its share (null without one), as the web editor sends it: only when a share is typed or
 * the wine already stores a composition; otherwise left out so the stored grapes save exactly as before.
 */
function toGrapeComposition(draft: AdminWineDraft): GrapeShare[] | undefined {
  const shares = grapeShares(draft).map(({ grape, percent }) => ({
    grape,
    percent: percent != null && Number.isFinite(percent) ? percent : null,
  }));
  const typed = shares.some(({ percent }) => percent != null);
  return typed || draft.hasStoredComposition ? shares : undefined;
}

function metersOrNull(value: string): number | null {
  const meters = parseAltitudeMeters(value);
  return meters != null && Number.isFinite(meters) ? meters : null;
}

function withComposition(grapeComposition: GrapeShare[] | undefined): { grapeComposition?: GrapeShare[] } {
  return grapeComposition ? { grapeComposition } : {};
}

/** The request body for POST /admin/wines and PATCH /admin/wines/{id}. */
export function toAdminWinePayload(draft: AdminWineDraft): AdminWinePayload {
  const altitudeMin = metersOrNull(draft.altitudeMin);
  const altitudeMax = metersOrNull(draft.altitudeMax);
  return {
    name: draft.name.trim(),
    wineType: draft.wineType,
    wineryId: draft.wineryId,
    vintage: draft.vintage,
    style: draft.style.trim() || null,
    grapes: draft.grapes,
    allergens: draft.allergens,
    alcoholContent: numberOrNull(draft.alcoholContent),
    descriptionEs: draft.descriptionEs.trim() || null,
    descriptionEn: draft.descriptionEn.trim() || null,
    imageUrl: draft.imageUrl.trim() || null,
    priceMin: numberOrNull(draft.priceMin),
    priceMax: numberOrNull(draft.priceMax),
    isFeatured: draft.isFeatured,
    isActive: draft.isActive,
    acidityScore: draft.acidityScore,
    tanninScore: draft.tanninScore,
    bodyScore: draft.bodyScore,
    sweetnessScore: draft.sweetnessScore,
    ...withComposition(toGrapeComposition(draft)),
    // A single typed altitude is sent as both ends.
    vineyardAltitudeMinMeters: altitudeMin ?? altitudeMax,
    vineyardAltitudeMaxMeters: altitudeMax ?? altitudeMin,
  };
}
