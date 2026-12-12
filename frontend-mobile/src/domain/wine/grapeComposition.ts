/**
 * Grape composition and vineyard altitude of a wine (#568): each grape with its share when a source states it
 * ("70% Merlot · 30% Pinot Noir") and the altitude of the wine's own vineyards ("1.100–1.300 m"). Pure rules: how
 * they read, how a backend composition is cleaned up and how the admin's numeric inputs are parsed.
 */

/** One grape of the wine and its share in percent (whole number 1..100), or null when no source states it. */
export interface GrapeShare {
  grape: string;
  percent: number | null;
}

/** Altitude of the wine's own vineyards in meters; a single altitude has min = max. */
export interface AltitudeRange {
  minMeters: number;
  maxMeters: number;
}

/** Limits shared with the backend: shares are whole percents adding up to 100 at most, altitudes 0..6000 m. */
export const GRAPE_PERCENT_LIMITS = { min: 1, max: 100, total: 100 } as const;
export const VINEYARD_ALTITUDE_LIMITS = { min: 0, max: 6000 } as const;

/** "70% Merlot · 30% Pinot Noir"; a grape without a share reads by its name only. */
export function formatGrapeComposition(composition: readonly GrapeShare[]): string {
  return composition
    .map(({ grape, percent }) => (percent != null ? `${percent}% ${grape}` : grape))
    .join(" · ");
}

/** The grapes line of a wine: its composition when it has one, otherwise the grape names as they read today. */
export function grapeLine(
  composition: readonly GrapeShare[] | null | undefined,
  grapes: readonly string[],
  separator: string,
): string {
  return composition?.length ? formatGrapeComposition(composition) : grapes.join(separator);
}

type GrapeShareInput = { grape?: string | null; percent?: number | null };

/** A backend composition with its named grapes only; null when it is missing or names no grape. */
export function grapeCompositionOrNull(input: readonly GrapeShareInput[] | null | undefined): GrapeShare[] | null {
  const shares = (input ?? []).flatMap((entry) => {
    const grape = entry.grape?.trim();
    return grape ? [{ grape, percent: entry.percent ?? null }] : [];
  });
  return shares.length ? shares : null;
}

/** "1.100–1.300 m", "950 m" when both ends match or only one is known, null when the wine has no altitude. */
export function formatVineyardAltitude(
  minMeters: number | null | undefined,
  maxMeters: number | null | undefined,
  formatNumber: (value: number) => string,
): string | null {
  const min = minMeters ?? maxMeters;
  const max = maxMeters ?? minMeters;
  if (min == null || max == null) return null;
  return min === max ? `${formatNumber(min)} m` : `${formatNumber(min)}–${formatNumber(max)} m`;
}

function parseWholeNumber(value: string, min: number, max: number): number | null {
  const trimmed = value.trim();
  if (!trimmed) return null;
  if (!/^\d+$/.test(trimmed)) return Number.NaN;
  const parsed = Number(trimmed);
  return parsed >= min && parsed <= max ? parsed : Number.NaN;
}

/** A typed grape share: blank is null, a whole number 1..100 is the share, anything else is NaN. */
export function parseGrapePercent(value: string): number | null {
  return parseWholeNumber(value, GRAPE_PERCENT_LIMITS.min, GRAPE_PERCENT_LIMITS.max);
}

/** A typed altitude: blank is null, whole meters 0..6000 are the altitude, anything else is NaN. */
export function parseAltitudeMeters(value: string): number | null {
  return parseWholeNumber(value, VINEYARD_ALTITUDE_LIMITS.min, VINEYARD_ALTITUDE_LIMITS.max);
}
