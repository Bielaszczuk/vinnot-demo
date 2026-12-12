import { describe, expect, it } from 'vitest'
import { CELLAR_NOTES_MAX_LENGTH, validateCellarNotes, validateCellarPrice } from './cellar.validators'

describe('validateCellarPrice', () => {
  it('accepts no price, zero and a stored-size price', () => {
    for (const value of [null, undefined, '', '0', 0, '1500.50', 99_999_999.99]) expect(validateCellarPrice(value)).toBeNull()
  })

  it('rejects a negative, an oversized and a non-numeric price', () => {
    expect(validateCellarPrice('-5')).toBe('cellar.errors.priceNegative')
    expect(validateCellarPrice(100_000_000)).toBe('cellar.errors.priceTooHigh')
    expect(validateCellarPrice('abc')).toBe('cellar.errors.priceInvalid')
  })
})

describe('validateCellarNotes', () => {
  it('accepts notes up to the limit and rejects longer ones', () => {
    expect(validateCellarNotes(null)).toBeNull()
    expect(validateCellarNotes('a'.repeat(CELLAR_NOTES_MAX_LENGTH))).toBeNull()
    expect(validateCellarNotes('a'.repeat(CELLAR_NOTES_MAX_LENGTH + 1))).toBe('cellar.errors.notesTooLong')
  })
})
