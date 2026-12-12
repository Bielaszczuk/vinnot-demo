import { describe, expect, it } from 'vitest'
import {
  SPOT_CODES,
  chartKindsFor,
  designForLayout,
  isSpotCode,
  newChart,
  slideDesignErrors,
  trimDesign,
  type SlideDesign,
} from './socialSlide'

const chartDesign: SlideDesign = {
  layout: 'CHART', spot: 'soil-clay', versusSpot: null,
  chart: { kind: 'DOTS', from: null, to: null, rows: [{ label: 'Cuerpo', value: 4, versus: null }] },
}

describe('social slide design', () => {
  it('knows the 40 spots of the backend catalog', () => {
    expect(SPOT_CODES).toHaveLength(40)
    expect(new Set(SPOT_CODES).size).toBe(40)
    expect(isSpotCode('grape-malbec')).toBe(true)
    expect(isSpotCode('pizza')).toBe(false)
    expect(isSpotCode(null)).toBe(false)
  })

  it('offers a scale only outside versus slides', () => {
    expect(chartKindsFor('CHART')).toEqual(['DOTS', 'BARS', 'SCALE'])
    expect(chartKindsFor('VERSUS')).toEqual(['DOTS', 'BARS'])
  })

  it('reshapes the design when the layout changes, keeping what still fits', () => {
    expect(designForLayout(chartDesign, null)).toBeNull()
    expect(designForLayout(null, 'CHART')).toEqual({ layout: 'CHART', spot: null, versusSpot: null, chart: newChart('CHART') })
    expect(designForLayout(chartDesign, 'SPOT')).toEqual({ layout: 'SPOT', spot: 'soil-clay', versusSpot: null, chart: null })
    expect(designForLayout(null, 'VERSUS')).toEqual({ layout: 'VERSUS', spot: null, versusSpot: null, chart: null })
    const scale = { ...chartDesign, chart: { ...chartDesign.chart!, kind: 'SCALE' as const, from: 'Ligero', to: 'Intenso' } }
    expect(designForLayout(scale, 'VERSUS')).toEqual({
      layout: 'VERSUS', spot: 'soil-clay', versusSpot: null,
      chart: { kind: 'DOTS', from: 'Ligero', to: 'Intenso', rows: [{ label: 'Cuerpo', value: 4, versus: 3 }] },
    })
    const versus = designForLayout({ ...scale, layout: 'VERSUS', versusSpot: 'soil-slate' }, 'VERSUS')!
    expect(versus.versusSpot).toBe('soil-slate')
    expect(designForLayout(versus, 'CHART')).toMatchObject({ versusSpot: null, chart: { rows: [{ versus: null }] } })
  })

  it('accepts a plain slide and every valid layout', () => {
    expect(slideDesignErrors(null)).toEqual([])
    expect(slideDesignErrors(undefined)).toEqual([])
    expect(slideDesignErrors(chartDesign)).toEqual([])
    expect(slideDesignErrors({ layout: 'SPOT', spot: 'rain', versusSpot: null, chart: null })).toEqual([])
    expect(slideDesignErrors({
      layout: 'VERSUS', spot: 'glass-white', versusSpot: 'glass-red',
      chart: { kind: 'BARS', from: null, to: null, rows: [{ label: 'Taninos', value: 1, versus: 5 }] },
    })).toEqual([])
  })

  it('refuses what the backend refuses', () => {
    expect(slideDesignErrors({ ...chartDesign, chart: null })).toEqual(['SLIDE_CHART_INVALID'])
    expect(slideDesignErrors({ ...chartDesign, layout: 'SPOT' })).toEqual(['SLIDE_CHART_INVALID'])
    expect(slideDesignErrors({ ...chartDesign, versusSpot: 'rain' })).toEqual(['SLIDE_CHART_INVALID'])
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, rows: [] } })).toEqual(['SLIDE_CHART_INVALID'])
    const six = Array.from({ length: 6 }, () => ({ label: 'x', value: 2, versus: null }))
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, rows: six } })).toEqual(['SLIDE_CHART_INVALID'])
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, rows: [{ label: 'x', value: 6, versus: null }] } })).toEqual(['SLIDE_CHART_INVALID'])
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, rows: [{ label: 'x', value: 2, versus: 3 }] } })).toEqual(['SLIDE_CHART_INVALID'])
    expect(slideDesignErrors({ ...chartDesign, layout: 'VERSUS', versusSpot: 'rain' })).toEqual(['SLIDE_CHART_INVALID'])
    expect(slideDesignErrors({
      ...chartDesign, layout: 'VERSUS', versusSpot: 'rain', chart: { kind: 'SCALE', from: 'a', to: 'b', rows: [{ label: 'x', value: 2, versus: 3 }] },
    })).toEqual(['SLIDE_CHART_INVALID'])
  })

  it('asks for both spots on a comparison, which would otherwise render as a plain vignette', () => {
    expect(slideDesignErrors({ layout: 'VERSUS', spot: 'glass-white', versusSpot: null, chart: null })).toEqual(['SLIDE_VERSUS_SPOTS'])
    expect(slideDesignErrors({ layout: 'VERSUS', spot: null, versusSpot: 'glass-red', chart: null })).toEqual(['SLIDE_VERSUS_SPOTS'])
    expect(slideDesignErrors({ layout: 'VERSUS', spot: 'glass-white', versusSpot: 'glass-red', chart: null })).toEqual([])
    expect(slideDesignErrors({ layout: 'SPOT', spot: null, versusSpot: null, chart: null })).toEqual([])
  })

  it('asks for row labels and scale ends of up to 24 characters', () => {
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, rows: [{ label: '  ', value: 2, versus: null }] } })).toEqual(['SLIDE_CHART_LABEL'])
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, rows: [{ label: 'x'.repeat(25), value: 2, versus: null }] } })).toEqual(['SLIDE_CHART_LABEL'])
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, kind: 'SCALE' } })).toEqual(['SLIDE_CHART_ENDS'])
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, kind: 'SCALE', from: 'Ligero', to: 'Intenso' } })).toEqual([])
    expect(slideDesignErrors({ ...chartDesign, chart: { ...chartDesign.chart!, to: 'x'.repeat(25) } })).toEqual(['SLIDE_CHART_ENDS'])
  })

  it('trims the chart texts and drops blank ends before saving', () => {
    const typed = { ...chartDesign, chart: { kind: 'SCALE' as const, from: ' Ligero ', to: '  ', rows: [{ label: ' Cuerpo ', value: 4, versus: null }] } }
    expect(trimDesign(typed).chart).toEqual({ kind: 'SCALE', from: 'Ligero', to: null, rows: [{ label: 'Cuerpo', value: 4, versus: null }] })
    expect(trimDesign({ layout: 'SPOT', spot: null, versusSpot: null, chart: null }).chart).toBeNull()
  })
})
