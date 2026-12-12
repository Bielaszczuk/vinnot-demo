import type { EventStatus } from './event.types'

export type EventStatusTone = 'success' | 'warning' | 'danger' | 'muted'

/**
 * What the event status row says: the organizer's state first (cancelled, postponed, draft, completed),
 * then whether it already happened, then sold out (by attendees or holds), otherwise upcoming.
 */
export function eventStatusDisplay(status: EventStatus, isUpcoming: boolean, soldOut: boolean): { key: string; tone: EventStatusTone } {
  if (status === 'CANCELLED') return { key: 'events.statusLabels.cancelled', tone: 'danger' }
  if (status === 'POSTPONED') return { key: 'events.statusLabels.postponed', tone: 'warning' }
  if (status === 'DRAFT') return { key: 'events.statusLabels.draft', tone: 'muted' }
  if (status === 'COMPLETED' || !isUpcoming) return { key: status === 'COMPLETED' ? 'events.statusLabels.completed' : 'events.past', tone: 'muted' }
  if (status === 'SOLD_OUT' || soldOut) return { key: 'events.statusLabels.sold_out', tone: 'danger' }
  return { key: 'events.statusUpcoming', tone: 'success' }
}
