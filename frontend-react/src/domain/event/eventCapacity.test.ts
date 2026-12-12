import { describe, expect, it } from 'vitest'
import { eventCapacity } from './eventCapacity'

describe('eventCapacity', () => {
  it('counts places held by pending registrations, so holds can sell an event out', () => {
    expect(eventCapacity({ maxAttendees: 2, currentAttendees: 0, heldAttendees: 2, availableSpots: 0 }))
      .toEqual({ held: 2, percent: 100, soldOut: true })
    expect(eventCapacity({ maxAttendees: 4, currentAttendees: 1, heldAttendees: 1, availableSpots: 2 }))
      .toEqual({ held: 1, percent: 50, soldOut: false })
  })

  it('trusts availableSpots = 0 and caps the bar at 100%', () => {
    expect(eventCapacity({ maxAttendees: 10, currentAttendees: 3, heldAttendees: 0, availableSpots: 0 }).soldOut).toBe(true)
    expect(eventCapacity({ maxAttendees: 2, currentAttendees: 3, heldAttendees: 0, availableSpots: null }).percent).toBe(100)
  })

  it('never fills or sells out an event without a capacity', () => {
    expect(eventCapacity({ maxAttendees: null, currentAttendees: 40, heldAttendees: -1, availableSpots: null }))
      .toEqual({ held: 0, percent: 0, soldOut: false })
  })
})
