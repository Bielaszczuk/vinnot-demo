import { describe, expect, it } from 'vitest'
import { attendanceConfirmErrorKey, eventBookingErrorKey } from './eventBookingError'

describe('event booking errors', () => {
  it('says a provider-paid registration is cancelled through the organizer', () => {
    expect(eventBookingErrorKey('PAID_REGISTRATION_REQUIRES_ORGANIZER', 'events.registration.cancelError'))
      .toBe('events.registration.paidRequiresOrganizer')
    expect(eventBookingErrorKey('SOMETHING_ELSE', 'events.registration.cancelError')).toBe('events.registration.cancelError')
  })

  it('explains why a completed or cancelled event refuses a status change', () => {
    expect(eventBookingErrorKey('CANNOT_PUBLISH', 'x')).toBe('eventEditor.errors.cannotPublish')
    expect(eventBookingErrorKey('CANNOT_DRAFT', 'x')).toBe('eventEditor.errors.cannotDraft')
    expect(eventBookingErrorKey('CANNOT_POSTPONE', 'x')).toBe('eventEditor.errors.cannotPostpone')
    expect(eventBookingErrorKey('CANNOT_CANCEL', 'x')).toBe('eventEditor.errors.cannotCancel')
    expect(eventBookingErrorKey('CANNOT_COMPLETE', 'x')).toBe('eventEditor.errors.cannotComplete')
  })

  it('explains an expired hold or a registration changed elsewhere, and asks for fresh data', () => {
    expect(attendanceConfirmErrorKey('REGISTRATION_HOLD_EXPIRED')).toEqual({ key: 'events.registration.holdExpired', stale: true })
    expect(attendanceConfirmErrorKey('INVALID_REGISTRATION_TRANSITION')).toEqual({ key: 'events.registration.noLongerPending', stale: true })
    expect(attendanceConfirmErrorKey('NETWORK_ERROR')).toEqual({ key: 'events.attendanceConfirmError', stale: false })
  })
})
