import type { ReactNode } from 'react'
import { illustrations, type IllustrationKey } from '@shared/illustrations'

/**
 * EventStateNotice — a cancelled or postponed event, announced inline with a small decorative watercolor.
 * The text carries the meaning; the notice keeps roughly the footprint of the former text banner.
 */
export function EventStateNotice({ illustration, tone, children, className = '' }: {
  illustration: IllustrationKey
  tone: 'danger' | 'warning'
  children: ReactNode
  className?: string
}) {
  const toneClass = tone === 'danger'
    ? 'border-danger/20 bg-danger-soft text-danger'
    : 'border-warning/25 bg-warning-soft text-warning'
  return (
    <p role="status" className={`flex items-center gap-3 rounded-xl border px-3 py-2 text-sm font-medium ${toneClass} ${className}`.trim()}>
      <img src={illustrations[illustration]} alt="" width={48} height={48} className="h-12 w-12 shrink-0 object-contain" />
      <span>{children}</span>
    </p>
  )
}
