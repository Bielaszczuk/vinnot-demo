/**
 * Preset reasons for moderation and review decisions (wine submissions and
 * event registrations).
 *
 * Every decision offers one-tap presets with one preselected, and free text
 * only under `OTHER`; a submission without a photo never offers a photo reason. Wine submission decisions send the preset code and the
 * note of `OTHER` (QM5-9); report decisions still send the localized label.
 */

import type { AdminWineSubmissionDecision } from './admin.types'
import type { EventRegistrationAction } from '../event/event.types'

export const OTHER_REASON = 'OTHER' as const
/** Sends no reason at all; keeps an optional reason one tap away without forcing one. */
export const NO_REASON = 'NONE' as const

/** Presets per wine submission decision, in display order; the first one is preselected. */
export const SUBMISSION_DECISION_REASONS = {
  APPROVE_NEW: ['VERIFIED_LABEL', 'NEW_TO_CATALOG', OTHER_REASON],
  MERGE_EXISTING: ['ALREADY_IN_CATALOG', 'SAME_WINE_OTHER_NAME', OTHER_REASON],
  REQUEST_CORRECTIONS: ['LABEL_UNREADABLE', 'MISSING_DETAILS', 'WRONG_DETAILS', OTHER_REASON],
  REJECT: ['NOT_A_WINE', 'DUPLICATE_SUBMISSION', 'INAPPROPRIATE', OTHER_REASON],
} as const satisfies Record<AdminWineSubmissionDecision, readonly string[]>

export type SubmissionDecisionReason =
  (typeof SUBMISSION_DECISION_REASONS)[AdminWineSubmissionDecision][number]

/** Presets that judge the label photo; a submission without a photo never offers them. */
const PHOTO_REASONS: ReadonlySet<SubmissionDecisionReason> = new Set<SubmissionDecisionReason>([
  'VERIFIED_LABEL', 'LABEL_UNREADABLE', 'WRONG_DETAILS', 'NOT_A_WINE',
])

/** The presets a decision offers for one submission, in display order; the first one is preselected. */
export function submissionDecisionReasons(
  decision: AdminWineSubmissionDecision,
  hasPhoto: boolean,
): readonly SubmissionDecisionReason[] {
  const reasons: readonly SubmissionDecisionReason[] = SUBMISSION_DECISION_REASONS[decision]
  return hasPhoto ? reasons : reasons.filter((reason) => !PHOTO_REASONS.has(reason))
}

/** Backend limit for a wine submission decision reason (`@Size(max = 500)`, required). */
export const MAX_SUBMISSION_REASON_LENGTH = 500

/**
 * Presets per organizer action that tells the attendee why. The reason stays
 * optional as before, so "no reason" comes first and is preselected; approving
 * keeps its optional free note. Codes match the mobile app.
 */
export const REGISTRATION_REVIEW_REASONS = {
  REJECT: [NO_REASON, 'EVENT_FULL', 'REQUIREMENTS_NOT_MET', 'DUPLICATE_REGISTRATION', OTHER_REASON],
  WAITLIST: [NO_REASON, 'EVENT_FULL', 'CONFIRMING_AVAILABILITY', OTHER_REASON],
} as const

export type RegistrationReviewReason =
  (typeof REGISTRATION_REVIEW_REASONS)[keyof typeof REGISTRATION_REVIEW_REASONS][number]

/** Backend limit for the organizer note (`@Size(max = 1000)`, optional). */
export const MAX_ORGANIZER_NOTE_LENGTH = 1000

/** The presets for an organizer action, or `null` when the action keeps a free note. */
export function registrationReviewReasons(
  action: EventRegistrationAction,
): readonly RegistrationReviewReason[] | null {
  return action === 'REJECT' || action === 'WAITLIST' ? REGISTRATION_REVIEW_REASONS[action] : null
}

/**
 * The reason text to send: the preset label, the trimmed note for `OTHER`
 * (empty when nothing was typed) or nothing for `NONE`, capped at the backend limit.
 */
export function presetReasonText(code: string, label: string, note: string, maxLength: number): string {
  if (code === NO_REASON) return ''
  const text = code === OTHER_REASON ? note.trim() : label.trim()
  return text.slice(0, maxLength)
}

/** What an organizer decision sends: a preset reason as a code, or free text (approval note, "Other"). */
export interface RegistrationReviewDecision {
  organizerNote?: string
  organizerNoteCode?: string
}

/**
 * Builds the decision for one registration. A preset reject or waitlist reason travels as its code, so the
 * attendee reads it in their own language; "Other" and approvals send the trimmed note; "No reason" sends
 * nothing. `reason` is null for actions without reasons (approve).
 */
export function registrationReviewDecision(
  reason: RegistrationReviewReason | null,
  note: string,
  maxLength: number,
): RegistrationReviewDecision {
  if (reason === NO_REASON) return {}
  if (reason !== null && reason !== OTHER_REASON) return { organizerNoteCode: reason }
  const text = note.trim().slice(0, maxLength)
  return text ? { organizerNote: text } : {}
}

const DECISION_REASON_CODES: ReadonlySet<string> = new Set(Object.values(SUBMISSION_DECISION_REASONS).flat())

/**
 * The reason an administrator gave for a decision (QM5-9): a known preset is translated with `label`, adding the note
 * stored in `reviewReason` for `OTHER`; a decision made before reason codes shows its stored text; `null` without either.
 */
export function submissionDecisionReasonText(
  code: string | null,
  reviewReason: string | null,
  label: (code: string) => string,
): string | null {
  const note = reviewReason?.trim() || null
  if (!code || !DECISION_REASON_CODES.has(code)) return note
  return code === OTHER_REASON && note ? `${label(code)}: ${note}` : label(code)
}
