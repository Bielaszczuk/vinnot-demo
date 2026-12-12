import { describe, expect, it } from 'vitest'
import {
  grapeCompositionError,
  grapePercentsOf,
  grapeShareLabel,
  mapGrapeCompositionFromRaw,
  toGrapeComposition,
  wineGrapeLabels,
} from './wine.grapeComposition'

describe('grape composition labels', () => {
  it('writes each grape with its percent, and only the name when there is no percent', () => {
    expect(grapeShareLabel({ grape: 'Merlot', percent: 70 })).toBe('70% Merlot')
    expect(grapeShareLabel({ grape: 'Pinot Noir', percent: null })).toBe('Pinot Noir')
  })

  it('reads the composition first and falls back to the grape names when there is none', () => {
    const composition = [{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: 30 }]
    expect(wineGrapeLabels(composition, ['Merlot', 'Pinot Noir'])).toEqual(['70% Merlot', '30% Pinot Noir'])
    expect(wineGrapeLabels([{ grape: 'Malbec', percent: null }], ['Malbec'])).toEqual(['Malbec'])
    expect(wineGrapeLabels(null, ['Malbec', 'Syrah'])).toEqual(['Malbec', 'Syrah'])
    expect(wineGrapeLabels([], ['Malbec'])).toEqual(['Malbec'])
    expect(wineGrapeLabels(undefined, [])).toEqual([])
  })
})

describe('grape composition mapping', () => {
  it('keeps well-formed entries and reads a missing percent as none', () => {
    expect(mapGrapeCompositionFromRaw([{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir' }]))
      .toEqual([{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: null }])
  })

  it('reads a missing or empty composition as none and drops entries without a grape name', () => {
    expect(mapGrapeCompositionFromRaw(null)).toBeNull()
    expect(mapGrapeCompositionFromRaw(undefined)).toBeNull()
    expect(mapGrapeCompositionFromRaw('Merlot')).toBeNull()
    expect(mapGrapeCompositionFromRaw([])).toBeNull()
    expect(mapGrapeCompositionFromRaw([{ grape: '  ', percent: 10 }, null, { percent: 5 }])).toBeNull()
    expect(mapGrapeCompositionFromRaw([{ grape: 'Malbec', percent: 'x' }])).toEqual([{ grape: 'Malbec', percent: null }])
  })
})

describe('grape composition editing', () => {
  it('pairs every chosen grape with its percent, in the chosen order', () => {
    expect(toGrapeComposition(['Merlot', 'Pinot Noir', 'Malbec'], { Merlot: 70, 'Pinot Noir': 30 })).toEqual([
      { grape: 'Merlot', percent: 70 },
      { grape: 'Pinot Noir', percent: 30 },
      { grape: 'Malbec', percent: null },
    ])
  })

  it('reads the percents of a stored composition by grape name', () => {
    expect(grapePercentsOf([{ grape: 'Merlot', percent: 70 }, { grape: 'Malbec', percent: null }]))
      .toEqual({ Merlot: 70, Malbec: null })
    expect(grapePercentsOf(null)).toEqual({})
  })

  it('accepts whole percents from 1 to 100 that add up to 100 at most', () => {
    expect(grapeCompositionError([{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: 30 }])).toBeNull()
    expect(grapeCompositionError([{ grape: 'Merlot', percent: 100 }])).toBeNull()
    expect(grapeCompositionError([{ grape: 'Merlot', percent: null }])).toBeNull()
    expect(grapeCompositionError([])).toBeNull()
  })

  it('rejects a percent outside 1..100 or with decimals, and a total over 100', () => {
    expect(grapeCompositionError([{ grape: 'Merlot', percent: 0 }])).toBe('grapePercentRange')
    expect(grapeCompositionError([{ grape: 'Merlot', percent: 101 }])).toBe('grapePercentRange')
    expect(grapeCompositionError([{ grape: 'Merlot', percent: 50.5 }])).toBe('grapePercentRange')
    expect(grapeCompositionError([{ grape: 'Merlot', percent: Number.NaN }])).toBe('grapePercentRange')
    expect(grapeCompositionError([{ grape: 'Merlot', percent: 70 }, { grape: 'Malbec', percent: 40 }])).toBe('grapePercentTotal')
  })
})
