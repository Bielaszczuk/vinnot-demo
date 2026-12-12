/**
 * The design of one carousel slide in the copy editor (#556): layout, spot illustrations from the closed catalog and
 * the mini-chart (kind, ends and one to five rows). Changing the layout keeps what still fits (`designForLayout`).
 */
import { useTranslation } from 'react-i18next'
import { Button } from '@components/ui/Button'
import {
  CHART_ROWS_MAX,
  CHART_ROWS_MIN,
  CHART_TEXT_MAX,
  CHART_VALUE_MAX,
  CHART_VALUE_MIN,
  SLIDE_LAYOUTS,
  SPOT_CODES,
  chartKindsFor,
  designForLayout,
  isSpotCode,
  newChart,
  newChartRow,
  versusSpotsMissing,
  type ChartKind,
  type MiniChart,
  type MiniChartRow,
  type SlideDesign,
  type SlideLayout,
} from '@domain/admin/socialSlide'

interface SlideDesignFieldsProps {
  /** Position of the slide, for unique field ids. */
  index: number
  design: SlideDesign | null | undefined
  onChange: (design: SlideDesign | null) => void
}

const FIELD = 'w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm'
const LABEL = 'text-xs text-gray-600'
const FIELD_ERROR = 'text-xs text-red-700'
const VALUES = Array.from({ length: CHART_VALUE_MAX - CHART_VALUE_MIN + 1 }, (_, offset) => CHART_VALUE_MIN + offset)

export function SlideDesignFields({ index, design, onChange }: SlideDesignFieldsProps) {
  const { t } = useTranslation()
  const id = (field: string) => `social-post-slide-${index}-${field}`
  const spotOptions = SPOT_CODES.map((code) => <option key={code} value={code}>{t(`admin.socialPosts.design.spots.${code}`)}</option>)
  const layout = design?.layout ?? null
  const versusIncomplete = versusSpotsMissing(design)
  /** Accessibility of a comparison spot that is still required. */
  const required = (missing: boolean, field: string) => (missing
    ? { 'aria-invalid': true, 'aria-describedby': id(`${field}-error`) }
    : {})
  const chart = design?.chart ?? null
  const setChart = (next: MiniChart | null) => design && onChange({ ...design, chart: next })
  const setRow = (rowIndex: number, patch: Partial<MiniChartRow>) => chart && setChart({
    ...chart, rows: chart.rows.map((row, position) => (position === rowIndex ? { ...row, ...patch } : row)),
  })

  return (
    <div className="space-y-2 border-t border-gray-200 pt-2">
      <div className="space-y-1">
        <label htmlFor={id('layout')} className={LABEL}>{t('admin.socialPosts.design.layout')}</label>
        <select
          id={id('layout')}
          value={layout ?? ''}
          onChange={(event) => onChange(designForLayout(design, (event.target.value || null) as SlideLayout | null))}
          className={FIELD}
        >
          <option value="">{t('admin.socialPosts.design.layouts.NONE')}</option>
          {SLIDE_LAYOUTS.map((code) => <option key={code} value={code}>{t(`admin.socialPosts.design.layouts.${code}`)}</option>)}
        </select>
      </div>

      {design && (
        <div className="grid gap-2 sm:grid-cols-2">
          <div className="space-y-1">
            <label htmlFor={id('spot')} className={LABEL}>{t(layout === 'VERSUS' ? 'admin.socialPosts.design.spotA' : 'admin.socialPosts.design.spot')}</label>
            <select
              id={id('spot')}
              value={design.spot ?? ''}
              onChange={(event) => onChange({ ...design, spot: isSpotCode(event.target.value) ? event.target.value : null })}
              className={FIELD}
              {...required(versusIncomplete && !design.spot, 'spot')}
            >
              <option value="">{t('admin.socialPosts.design.noSpot')}</option>
              {spotOptions}
            </select>
            {versusIncomplete && !design.spot && <p id={id('spot-error')} className={FIELD_ERROR}>{t('admin.socialPosts.design.spotRequired')}</p>}
          </div>
          {layout === 'VERSUS' && (
            <div className="space-y-1">
              <label htmlFor={id('versus-spot')} className={LABEL}>{t('admin.socialPosts.design.spotB')}</label>
              <select
                id={id('versus-spot')}
                value={design.versusSpot ?? ''}
                onChange={(event) => onChange({ ...design, versusSpot: isSpotCode(event.target.value) ? event.target.value : null })}
                className={FIELD}
                {...required(!design.versusSpot, 'versus-spot')}
              >
                <option value="">{t('admin.socialPosts.design.noSpot')}</option>
                {spotOptions}
              </select>
              {!design.versusSpot && <p id={id('versus-spot-error')} className={FIELD_ERROR}>{t('admin.socialPosts.design.spotRequired')}</p>}
            </div>
          )}
        </div>
      )}

      {layout === 'VERSUS' && (
        chart
          ? <Button type="button" variant="ghost" size="sm" onClick={() => setChart(null)}>{t('admin.socialPosts.design.removeChart')}</Button>
          : <Button type="button" variant="outline" size="sm" onClick={() => setChart(newChart('VERSUS'))}>{t('admin.socialPosts.design.addChart')}</Button>
      )}

      {layout && chart && (
        <fieldset className="space-y-2 rounded-lg bg-white p-2">
          <legend className={LABEL}>{t('admin.socialPosts.design.chart')}</legend>
          <div className="grid gap-2 sm:grid-cols-3">
            <div className="space-y-1">
              <label htmlFor={id('chart-kind')} className={LABEL}>{t('admin.socialPosts.design.chartKind')}</label>
              <select id={id('chart-kind')} value={chart.kind} onChange={(event) => setChart({ ...chart, kind: event.target.value as ChartKind })} className={FIELD}>
                {chartKindsFor(layout).map((kind) => <option key={kind} value={kind}>{t(`admin.socialPosts.design.chartKinds.${kind}`)}</option>)}
              </select>
            </div>
            <div className="space-y-1">
              <label htmlFor={id('chart-from')} className={LABEL}>{t('admin.socialPosts.design.chartFrom')}</label>
              <input id={id('chart-from')} value={chart.from ?? ''} maxLength={CHART_TEXT_MAX} onChange={(event) => setChart({ ...chart, from: event.target.value })} className={FIELD} />
            </div>
            <div className="space-y-1">
              <label htmlFor={id('chart-to')} className={LABEL}>{t('admin.socialPosts.design.chartTo')}</label>
              <input id={id('chart-to')} value={chart.to ?? ''} maxLength={CHART_TEXT_MAX} onChange={(event) => setChart({ ...chart, to: event.target.value })} className={FIELD} />
            </div>
          </div>
          {chart.rows.map((row, rowIndex) => (
            <div key={rowIndex} className="flex flex-wrap items-end gap-2">
              <div className="min-w-0 flex-1 space-y-1">
                <label htmlFor={id(`row-${rowIndex}-label`)} className={LABEL}>{t('admin.socialPosts.design.rowLabel', { index: rowIndex + 1 })}</label>
                <input id={id(`row-${rowIndex}-label`)} value={row.label} maxLength={CHART_TEXT_MAX} onChange={(event) => setRow(rowIndex, { label: event.target.value })} className={FIELD} />
              </div>
              <div className="space-y-1">
                <label htmlFor={id(`row-${rowIndex}-value`)} className={LABEL}>{t(layout === 'VERSUS' ? 'admin.socialPosts.design.valueA' : 'admin.socialPosts.design.value')}</label>
                <select id={id(`row-${rowIndex}-value`)} value={row.value} onChange={(event) => setRow(rowIndex, { value: Number(event.target.value) })} className={FIELD}>
                  {VALUES.map((value) => <option key={value} value={value}>{value}</option>)}
                </select>
              </div>
              {layout === 'VERSUS' && (
                <div className="space-y-1">
                  <label htmlFor={id(`row-${rowIndex}-versus`)} className={LABEL}>{t('admin.socialPosts.design.valueB')}</label>
                  <select id={id(`row-${rowIndex}-versus`)} value={row.versus ?? CHART_VALUE_MIN} onChange={(event) => setRow(rowIndex, { versus: Number(event.target.value) })} className={FIELD}>
                    {VALUES.map((value) => <option key={value} value={value}>{value}</option>)}
                  </select>
                </div>
              )}
              {chart.rows.length > CHART_ROWS_MIN && (
                <button
                  type="button"
                  onClick={() => setChart({ ...chart, rows: chart.rows.filter((_, position) => position !== rowIndex) })}
                  className="pb-2 text-xs text-red-700 hover:underline"
                >
                  {t('admin.socialPosts.design.removeRow', { index: rowIndex + 1 })}
                </button>
              )}
            </div>
          ))}
          {chart.rows.length < CHART_ROWS_MAX && (
            <Button type="button" variant="outline" size="sm" onClick={() => setChart({ ...chart, rows: [...chart.rows, newChartRow(layout)] })}>
              {t('admin.socialPosts.design.addRow')}
            </Button>
          )}
        </fieldset>
      )}
    </div>
  )
}
