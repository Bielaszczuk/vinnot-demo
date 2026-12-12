import type { Event } from './event.types'

export interface EventCapacity {
  /** Places held by pending registrations (payment or attendee confirmation). */
  held: number
  /** Share of the capacity that is taken or held, 0-100; 0 without a capacity. */
  percent: number
  /** No place is left, counting the held ones. */
  soldOut: boolean
}

type CapacityInput = Pick<Event, 'maxAttendees' | 'currentAttendees' | 'heldAttendees' | 'availableSpots'>

/**
 * Capacity as the backend counts it: confirmed attendees plus places held for pending registrations
 * (`availableSpots = max − current − held`). A full event by holds is sold out too.
 */
export function eventCapacity(event: CapacityInput): EventCapacity {
  const held = Math.max(0, event.heldAttendees || 0)
  if (!event.maxAttendees) return { held, percent: 0, soldOut: false }
  const taken = event.currentAttendees + held
  return {
    held,
    percent: Math.min(100, (taken / event.maxAttendees) * 100),
    soldOut: event.availableSpots === 0 || taken >= event.maxAttendees,
  }
}
