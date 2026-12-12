import { describe, expect, it } from 'vitest'
import { eventStatusDisplay } from './eventStatusDisplay'

describe('eventStatusDisplay', () => {
  it('names postponed, draft, completed and cancelled events instead of calling them upcoming', () => {
    expect(eventStatusDisplay('POSTPONED', true, false)).toEqual({ key: 'events.statusLabels.postponed', tone: 'warning' })
    expect(eventStatusDisplay('DRAFT', true, false)).toEqual({ key: 'events.statusLabels.draft', tone: 'muted' })
    expect(eventStatusDisplay('COMPLETED', false, false)).toEqual({ key: 'events.statusLabels.completed', tone: 'muted' })
    expect(eventStatusDisplay('CANCELLED', true, false)).toEqual({ key: 'events.statusLabels.cancelled', tone: 'danger' })
  })

  it('says sold out for a full upcoming event, past once it happened, and upcoming otherwise', () => {
    expect(eventStatusDisplay('PUBLISHED', true, true)).toEqual({ key: 'events.statusLabels.sold_out', tone: 'danger' })
    expect(eventStatusDisplay('SOLD_OUT', true, false)).toEqual({ key: 'events.statusLabels.sold_out', tone: 'danger' })
    expect(eventStatusDisplay('PUBLISHED', false, true)).toEqual({ key: 'events.past', tone: 'muted' })
    expect(eventStatusDisplay('PUBLISHED', true, false)).toEqual({ key: 'events.statusUpcoming', tone: 'success' })
  })
})
