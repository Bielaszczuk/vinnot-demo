/**
 * Preview of a slide mini-chart (#556): rows of one to five dots, bars, or markers on a line between two ends; on a
 * versus slide each row also shows the second side. Each row names its values for screen readers.
 */
import { useTranslation } from 'react-i18next'
import { CHART_VALUE_MAX, type MiniChart, type MiniChartRow } from '@domain/admin/socialSlide'

const DOTS = Array.from({ length: CHART_VALUE_MAX }, (_, index) => index + 1)

function Dots({ value, tone }: { value: number; tone: string }) {
  return (
    <span className="flex gap-0.5" aria-hidden="true">
      {DOTS.map((dot) => <span key={dot} className={`h-2 w-2 rounded-full ${dot <= value ? tone : 'bg-wine-100'}`} />)}
    </span>
  )
}

function Bar({ value, tone }: { value: number; tone: string }) {
  return (
    <span className="block h-2 w-full rounded-full bg-wine-100" aria-hidden="true">
      <span className={`block h-2 rounded-full ${tone}`} style={{ width: `${(value / CHART_VALUE_MAX) * 100}%` }} />
    </span>
  )
}

function Marker({ value, tone }: { value: number; tone: string }) {
  const left = ((value - 1) / (CHART_VALUE_MAX - 1)) * 100
  return (
    <span className="relative block h-2 w-full" aria-hidden="true">
      <span className="absolute inset-x-0 top-1/2 h-px bg-wine-300" />
      <span className={`absolute top-0 h-2 w-2 -translate-x-1/2 rounded-full ${tone}`} style={{ left: `${left}%` }} />
    </span>
  )
}

const MARKS = { DOTS: Dots, BARS: Bar, SCALE: Marker } as const

function rowLabel(row: MiniChartRow, describe: (value: number) => string): string {
  return row.versus === null ? `${row.label}: ${describe(row.value)}` : `${row.label}: ${describe(row.value)} / ${describe(row.versus)}`
}

export function MiniChartPreview({ chart }: { chart: MiniChart }) {
  const { t } = useTranslation()
  const Mark = MARKS[chart.kind]
  const describe = (value: number) => t('admin.socialPosts.design.chartValue', { value, max: CHART_VALUE_MAX })
  return (
    <div className="space-y-1.5" data-chart={chart.kind}>
      {(chart.from || chart.to) && (
        <p className="flex justify-between text-2xs uppercase tracking-wide text-wine-600"><span>{chart.from}</span><span>{chart.to}</span></p>
      )}
      <ul className="space-y-1">
        {chart.rows.map((row, index) => (
          <li key={`${index}-${row.label}`} aria-label={rowLabel(row, describe)} className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-2 text-2xs text-wine-900">
            <span className="truncate">{row.label}</span>
            <span className="flex w-20 flex-col gap-0.5">
              <Mark value={row.value} tone="bg-wine-700" />
              {row.versus !== null && <Mark value={row.versus} tone="bg-amber-500" />}
            </span>
          </li>
        ))}
      </ul>
    </div>
  )
}
