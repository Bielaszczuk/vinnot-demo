import { describe, expect, it } from 'vitest'
import { altitudeRangeOf, formatAltitudeRange, vineyardAltitudeErrors } from './wine.altitude'

describe('vineyard altitude range', () => {
  it('builds a range from both bounds and a single value from one bound', () => {
    expect(altitudeRangeOf(1100, 1300)).toEqual({ minMeters: 1100, maxMeters: 1300 })
    expect(altitudeRangeOf(1200, null)).toEqual({ minMeters: 1200, maxMeters: 1200 })
    expect(altitudeRangeOf(undefined, 950)).toEqual({ minMeters: 950, maxMeters: 950 })
    expect(altitudeRangeOf(null, null)).toBeNull()
    expect(altitudeRangeOf(undefined, undefined)).toBeNull()
  })

  it('formats a range, or one value when both bounds match, in the reader language', () => {
    expect(formatAltitudeRange({ minMeters: 1100, maxMeters: 1300 }, 'es-AR')).toBe('1.100–1.300 m')
    expect(formatAltitudeRange({ minMeters: 1100, maxMeters: 1300 }, 'en-US')).toBe('1,100–1,300 m')
    expect(formatAltitudeRange({ minMeters: 1200, maxMeters: 1200 }, 'es-AR')).toBe('1.200 m')
    expect(formatAltitudeRange({ minMeters: 0, maxMeters: 450 }, 'es-AR')).toBe('0–450 m')
  })
})

describe('vineyard altitude validation', () => {
  it('accepts whole meters from 0 to 6000 with the minimum not above the maximum', () => {
    expect(vineyardAltitudeErrors(1100, 1300)).toEqual([])
    expect(vineyardAltitudeErrors(0, 6000)).toEqual([])
    expect(vineyardAltitudeErrors(1200, null)).toEqual([])
    expect(vineyardAltitudeErrors(null, null)).toEqual([])
  })

  it('flags each bound outside 0..6000 or with decimals, and a minimum above the maximum', () => {
    expect(vineyardAltitudeErrors(-1, 7000)).toEqual([
      { bound: 'min', code: 'altitudeRange' },
      { bound: 'max', code: 'altitudeRange' },
    ])
    expect(vineyardAltitudeErrors(10.5, null)).toEqual([{ bound: 'min', code: 'altitudeRange' }])
    expect(vineyardAltitudeErrors(1500, 1200)).toEqual([{ bound: 'max', code: 'altitudeOrder' }])
  })
})
