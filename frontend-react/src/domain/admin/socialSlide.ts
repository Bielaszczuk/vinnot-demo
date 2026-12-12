/**
 * The optional design of a carousel content slide (#556): a layout, a spot illustration from a closed catalog and a
 * mini-chart. It mirrors the backend rules (`PostCopy.Slide`, `MiniChart`, `SpotKey`): a slide without a design keeps the
 * plain title and body card.
 */

/** `SPOT` a spot with a headline and a caption strip, `CHART` the same with a mini-chart, `VERSUS` two things side by side. */
export const SLIDE_LAYOUTS = ['SPOT', 'CHART', 'VERSUS'] as const
export type SlideLayout = (typeof SLIDE_LAYOUTS)[number]

/** The 40 watercolor spots the renderer may draw, by their kebab-case art code, grouped by concept. */
export const SPOT_CODES = [
  'soil-limestone', 'soil-clay', 'soil-granite', 'soil-slate',
  'sun-climate', 'relief-altitude', 'rain', 'thermometer',
  'barrel', 'steel-tank', 'map-vineyard',
  'vine-spring', 'vine-summer', 'vine-autumn', 'vine-winter',
  'grape-malbec', 'grape-cabernet-sauvignon', 'grape-merlot', 'grape-syrah', 'grape-tempranillo',
  'grape-pinot-noir', 'grape-chardonnay', 'grape-sauvignon-blanc', 'grape-torrontes',
  'glass-white', 'glass-rose', 'glass-red', 'glass-orange',
  'aroma-red-fruit', 'aroma-black-fruit', 'aroma-citrus', 'aroma-floral', 'aroma-spice', 'aroma-wood',
  'food-cheese', 'food-red-meat', 'food-poultry', 'food-fish', 'food-vegetables', 'food-dessert',
] as const
export type SpotCode = (typeof SPOT_CODES)[number]

/** `DOTS` one to five dots per row, `BARS` the same as bars, `SCALE` markers on one line from `from` to `to`. */
export const CHART_KINDS = ['DOTS', 'BARS', 'SCALE'] as const
export type ChartKind = (typeof CHART_KINDS)[number]

export const CHART_ROWS_MIN = 1
export const CHART_ROWS_MAX = 5
export const CHART_TEXT_MAX = 24
export const CHART_VALUE_MIN = 1
export const CHART_VALUE_MAX = 5
/** The value a new row (and a new second side) starts with: the middle of the scale. */
export const CHART_VALUE_DEFAULT = 3

export interface MiniChartRow {
  label: string
  /** 1 to 5. */
  value: number
  /** The second side's value on a `VERSUS` slide; `null` otherwise. */
  versus: number | null
}

export interface MiniChart {
  kind: ChartKind
  /** Ends of the line; required on a `SCALE`, optional otherwise. */
  from: string | null
  to: string | null
  rows: MiniChartRow[]
}

export interface SlideDesign {
  layout: SlideLayout
  spot: SpotCode | null
  /** The second side's spot, only on a `VERSUS` slide. */
  versusSpot: SpotCode | null
  /** Required on `CHART` (rows without a second side); optional on `VERSUS` (dots or bars comparing both sides). */
  chart: MiniChart | null
}

export type SlideDesignError = 'SLIDE_CHART_INVALID' | 'SLIDE_CHART_LABEL' | 'SLIDE_CHART_ENDS' | 'SLIDE_VERSUS_SPOTS'

/** A `VERSUS` slide draws its two sides from their spots: without both it would render as a plain vignette. */
export function versusSpotsMissing(design: SlideDesign | null | undefined): boolean {
  return design?.layout === 'VERSUS' && (!design.spot || !design.versusSpot)
}

export function isSpotCode(value: string | null | undefined): value is SpotCode {
  return SPOT_CODES.some((code) => code === value)
}

/** The kinds a layout's chart may use: a `VERSUS` chart compares rows, which a scale cannot. */
export function chartKindsFor(layout: SlideLayout): readonly ChartKind[] {
  return layout === 'VERSUS' ? ['DOTS', 'BARS'] : CHART_KINDS
}

export function newChartRow(layout: SlideLayout): MiniChartRow {
  return { label: '', value: CHART_VALUE_DEFAULT, versus: layout === 'VERSUS' ? CHART_VALUE_DEFAULT : null }
}

export function newChart(layout: SlideLayout): MiniChart {
  return { kind: 'DOTS', from: null, to: null, rows: [newChartRow(layout)] }
}

/** The chart reshaped for a layout: a second side on every row for `VERSUS` (never a scale), none otherwise. */
function chartFor(chart: MiniChart, layout: SlideLayout): MiniChart {
  const versus = layout === 'VERSUS'
  return {
    ...chart,
    kind: versus && chart.kind === 'SCALE' ? 'DOTS' : chart.kind,
    rows: chart.rows.map((row) => ({ ...row, versus: versus ? row.versus ?? CHART_VALUE_DEFAULT : null })),
  }
}

/**
 * The design after picking a layout, keeping what still fits: the spot always, the second spot only on `VERSUS`, the
 * chart reshaped (a `SPOT` drops it, a `CHART` starts one). `null` goes back to the plain card.
 */
export function designForLayout(current: SlideDesign | null | undefined, layout: SlideLayout | null): SlideDesign | null {
  if (!layout) return null
  const chart = current?.chart ?? null
  return {
    layout,
    spot: current?.spot ?? null,
    versusSpot: layout === 'VERSUS' ? current?.versusSpot ?? null : null,
    chart: layout === 'SPOT' ? null : chart ? chartFor(chart, layout) : layout === 'CHART' ? newChart(layout) : null,
  }
}

const textFits = (value: string | null, required: boolean) => {
  const text = value?.trim() ?? ''
  return text ? text.length <= CHART_TEXT_MAX : !required
}

const valueFits = (value: number) => Number.isInteger(value) && value >= CHART_VALUE_MIN && value <= CHART_VALUE_MAX

/**
 * What blocks saving a slide design, in the backend's terms, plus both spots of a comparison (the backend accepts a
 * comparison without them and renders a plain vignette); empty for a plain slide or a valid design.
 */
export function slideDesignErrors(design: SlideDesign | null | undefined): SlideDesignError[] {
  if (!design) return []
  const { layout, chart } = design
  const errors: SlideDesignError[] = []
  const structural = (layout === 'CHART' && !chart)
    || (layout === 'SPOT' && chart !== null)
    || (layout !== 'VERSUS' && design.versusSpot !== null)
    || (chart !== null && (
      chart.rows.length < CHART_ROWS_MIN || chart.rows.length > CHART_ROWS_MAX
      || !chartKindsFor(layout).includes(chart.kind)
      || chart.rows.some((row) => !valueFits(row.value)
        || (layout === 'VERSUS' ? row.versus === null || !valueFits(row.versus) : row.versus !== null))
    ))
  if (structural) errors.push('SLIDE_CHART_INVALID')
  if (chart && chart.rows.some((row) => !textFits(row.label, true))) errors.push('SLIDE_CHART_LABEL')
  if (chart && (!textFits(chart.from, chart.kind === 'SCALE') || !textFits(chart.to, chart.kind === 'SCALE'))) {
    errors.push('SLIDE_CHART_ENDS')
  }
  if (versusSpotsMissing(design)) errors.push('SLIDE_VERSUS_SPOTS')
  return errors
}

/** The design as it is saved: chart texts trimmed and blank ends dropped. */
export function trimDesign(design: SlideDesign): SlideDesign {
  const { chart } = design
  return {
    ...design,
    chart: chart
      ? {
        ...chart,
        from: chart.from?.trim() || null,
        to: chart.to?.trim() || null,
        rows: chart.rows.map((row) => ({ ...row, label: row.label.trim() })),
      }
      : null,
  }
}
