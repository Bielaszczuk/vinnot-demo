/**
 * Limits of a cellar entry, mirroring the API (`UpdateCellarEntryRequest`:
 * price zero or more, notes up to 10,000 characters; prices are stored as
 * numeric(10,2)). Errors are i18n keys the forms translate where they show them.
 */
export const CELLAR_NOTES_MAX_LENGTH = 10000
export const CELLAR_PRICE_MAX = 99_999_999.99

export type CellarPriceError = 'cellar.errors.priceNegative' | 'cellar.errors.priceTooHigh' | 'cellar.errors.priceInvalid'

/** Checks a purchase price as typed; an empty value means "no price" and is valid. */
export function validateCellarPrice(value: string | number | null | undefined): CellarPriceError | null {
  if (value === null || value === undefined || value === '') return null
  const price = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(price)) return 'cellar.errors.priceInvalid'
  if (price < 0) return 'cellar.errors.priceNegative'
  if (price > CELLAR_PRICE_MAX) return 'cellar.errors.priceTooHigh'
  return null
}

export type CellarNotesError = 'cellar.errors.notesTooLong'

export function validateCellarNotes(value: string | null | undefined): CellarNotesError | null {
  return (value?.length ?? 0) > CELLAR_NOTES_MAX_LENGTH ? 'cellar.errors.notesTooLong' : null
}
