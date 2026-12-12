import { describe, expect, it } from 'vitest'
import { wineAllergenCode } from './wine.allergens'

describe('wineAllergenCode', () => {
  it('reads a stored code and the Spanish or English word as the same allergen', () => {
    expect(wineAllergenCode('SULFITES')).toBe('SULFITES')
    expect(wineAllergenCode('Sulfitos')).toBe('SULFITES')
    expect(wineAllergenCode(' sulfites ')).toBe('SULFITES')
    expect(wineAllergenCode('WHEAT_PROTEIN')).toBe('WHEAT_PROTEIN')
    expect(wineAllergenCode('Proteína de trigo')).toBe('WHEAT_PROTEIN')
    expect(wineAllergenCode('Huevo')).toBe('EGG')
  })

  it('returns null for a value it does not know', () => {
    expect(wineAllergenCode('Avellanas')).toBeNull()
  })
})
