/**
 * Grape composition of a wine (#568): each grape with its share of the blend, when a source states it. The plain
 * grape list (`grapes`) stays the names; the composition adds the percents. Limits mirror the backend rule:
 * whole percents from 1 to 100 that add up to 100 at most.
 */

export interface GrapeShare {
  grape: string
  /** Whole percent of the blend, or null when no source states it. */
  percent: number | null
}

export const MIN_GRAPE_PERCENT = 1
export const MAX_GRAPE_PERCENT = 100

export type GrapeCompositionErrorCode = 'grapePercentRange' | 'grapePercentTotal'

/** "70% Merlot", or just "Merlot" when the share is unknown. */
export function grapeShareLabel(share: GrapeShare): string {
  return share.percent == null ? share.grape : `${share.percent}% ${share.grape}`
}

/** The grapes as readers see them: the composition with percents when there is one, else the plain names. */
export function wineGrapeLabels(composition: readonly GrapeShare[] | null | undefined, grapes: readonly string[]): string[] {
  return composition && composition.length > 0 ? composition.map(grapeShareLabel) : [...grapes]
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

/** Reads a composition off the wire; entries without a grape name are dropped and an empty result is none. */
export function mapGrapeCompositionFromRaw(raw: unknown): GrapeShare[] | null {
  if (!Array.isArray(raw)) return null
  const shares = raw.flatMap((entry): GrapeShare[] => {
    if (!isRecord(entry) || typeof entry.grape !== 'string' || !entry.grape.trim()) return []
    return [{ grape: entry.grape, percent: typeof entry.percent === 'number' ? entry.percent : null }]
  })
  return shares.length > 0 ? shares : null
}

/** The composition to save: every chosen grape, in the chosen order, with its percent when one was entered. */
export function toGrapeComposition(grapes: readonly string[], percents: Readonly<Record<string, number | null>>): GrapeShare[] {
  return grapes.map((grape) => ({ grape, percent: percents[grape] ?? null }))
}

/** The percents of a stored composition, by grape name, for the editor. */
export function grapePercentsOf(composition: readonly GrapeShare[] | null | undefined): Record<string, number | null> {
  return Object.fromEntries((composition ?? []).map((share) => [share.grape, share.percent]))
}

function validPercent(percent: number): boolean {
  return Number.isInteger(percent) && percent >= MIN_GRAPE_PERCENT && percent <= MAX_GRAPE_PERCENT
}

/** The first rule the composition breaks, or null when it is valid. */
export function grapeCompositionError(shares: readonly GrapeShare[]): GrapeCompositionErrorCode | null {
  const percents = shares.flatMap((share) => (share.percent == null ? [] : [share.percent]))
  if (percents.some((percent) => !validPercent(percent))) return 'grapePercentRange'
  const total = percents.reduce((sum, percent) => sum + percent, 0)
  return total > MAX_GRAPE_PERCENT ? 'grapePercentTotal' : null
}
