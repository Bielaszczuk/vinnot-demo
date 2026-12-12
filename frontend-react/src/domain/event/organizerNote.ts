import type { EventRegistration } from './event.types'

/**
 * Translation key of the preset reason the organizer chose (`organizerNoteCode`), read by the status it
 * explains: a rejection uses the reject reasons and a waitlist the waitlist reasons. `null` when there is no
 * code or it does not belong to that status; free text (`organizerNote`) is then shown as written.
 */
export function organizerNoteKey(registration: Pick<EventRegistration, 'status' | 'organizerNoteCode'>): string | null {
  const code = registration.organizerNoteCode
  if (!code) return null
  if (registration.status === 'REJECTED') return `events.registrationManager.reasons.REJECT.${code}`
  if (registration.status === 'WAITLISTED') return `events.registrationManager.reasons.WAITLIST.${code}`
  return null
}
