import { describe, expect, it } from 'vitest'
import { organizerNoteKey } from './organizerNote'

describe('organizerNoteKey', () => {
  it('reads the code with the reasons of the status it explains', () => {
    expect(organizerNoteKey({ status: 'REJECTED', organizerNoteCode: 'EVENT_FULL' }))
      .toBe('events.registrationManager.reasons.REJECT.EVENT_FULL')
    expect(organizerNoteKey({ status: 'WAITLISTED', organizerNoteCode: 'GROUP_EXCEEDS_CAPACITY' }))
      .toBe('events.registrationManager.reasons.WAITLIST.GROUP_EXCEEDS_CAPACITY')
  })

  it('has no key without a code or for another status', () => {
    expect(organizerNoteKey({ status: 'REJECTED', organizerNoteCode: null })).toBeNull()
    expect(organizerNoteKey({ status: 'CONFIRMED', organizerNoteCode: 'EVENT_FULL' })).toBeNull()
  })
})
