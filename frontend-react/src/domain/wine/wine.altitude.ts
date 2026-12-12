/**
 * Altitude of a wine's own vineyards (#568), in meters above sea level. A single known value is stored as a range
 * whose minimum and maximum match. Limits mirror the backend rule: whole meters from 0 to 6000, minimum ≤ maximum.
 */

export interface AltitudeRange {
  minMeters: number
  maxMeters: number
}

export const MIN_ALTITUDE_METERS = 0
export const MAX_ALTITUDE_METERS = 6000

export type VineyardAltitudeErrorCode = 'altitudeRange' | 'altitudeOrder'

export interface VineyardAltitudeError {
  bound: 'min' | 'max'
  code: VineyardAltitudeErrorCode
}

/** The range both bounds describe; one known bound stands for a single value; none means no altitude. */
export function altitudeRangeOf(min: number | null | undefined, max: number | null | undefined): AltitudeRange | null {
  const low = min ?? max
  const high = max ?? min
  return low == null || high == null ? null : { minMeters: low, maxMeters: high }
}

/** "1.100–1.300 m" (or "1,100–1,300 m"), or "1.200 m" when both bounds match. */
export function formatAltitudeRange(range: AltitudeRange, locale: string): string {
  const meters = new Intl.NumberFormat(locale, { maximumFractionDigits: 0 })
  return range.minMeters === range.maxMeters
    ? `${meters.format(range.minMeters)} m`
    : `${meters.format(range.minMeters)}–${meters.format(range.maxMeters)} m`
}

function validMeters(meters: number): boolean {
  return Number.isInteger(meters) && meters >= MIN_ALTITUDE_METERS && meters <= MAX_ALTITUDE_METERS
}

/** Every rule the entered bounds break; empty when they are valid or absent. */
export function vineyardAltitudeErrors(min: number | null, max: number | null): VineyardAltitudeError[] {
  const errors: VineyardAltitudeError[] = []
  if (min != null && !validMeters(min)) errors.push({ bound: 'min', code: 'altitudeRange' })
  if (max != null && !validMeters(max)) errors.push({ bound: 'max', code: 'altitudeRange' })
  if (errors.length === 0 && min != null && max != null && min > max) errors.push({ bound: 'max', code: 'altitudeOrder' })
  return errors
}
