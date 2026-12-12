import { describe, expect, it } from 'vitest'
import {
  MAX_ORGANIZER_NOTE_LENGTH,
  MAX_SUBMISSION_REASON_LENGTH,
  REGISTRATION_REVIEW_REASONS,
  registrationReviewDecision,
  SUBMISSION_DECISION_REASONS,
  presetReasonText,
  submissionDecisionReasonText,
  submissionDecisionReasons,
  registrationReviewReasons,
} from './moderationReasons'

describe('wine submission decision reasons', () => {
  it('drops the photo reasons for a submission without a photo and keeps every preset otherwise', () => {
    expect(submissionDecisionReasons('REJECT', true)).toEqual(SUBMISSION_DECISION_REASONS.REJECT)
    expect(submissionDecisionReasons('REJECT', false)).toEqual(['DUPLICATE_SUBMISSION', 'INAPPROPRIATE', 'OTHER'])
    expect(submissionDecisionReasons('APPROVE_NEW', false)).toEqual(['NEW_TO_CATALOG', 'OTHER'])
    expect(submissionDecisionReasons('REQUEST_CORRECTIONS', false)).toEqual(['MISSING_DETAILS', 'OTHER'])
    expect(submissionDecisionReasons('MERGE_EXISTING', false)).toEqual(SUBMISSION_DECISION_REASONS.MERGE_EXISTING)
  })

  it('offers its own one-tap presets for every decision, always ending with Other', () => {
    expect(SUBMISSION_DECISION_REASONS).toEqual({
      APPROVE_NEW: ['VERIFIED_LABEL', 'NEW_TO_CATALOG', 'OTHER'],
      MERGE_EXISTING: ['ALREADY_IN_CATALOG', 'SAME_WINE_OTHER_NAME', 'OTHER'],
      REQUEST_CORRECTIONS: ['LABEL_UNREADABLE', 'MISSING_DETAILS', 'WRONG_DETAILS', 'OTHER'],
      REJECT: ['NOT_A_WINE', 'DUPLICATE_SUBMISSION', 'INAPPROPRIATE', 'OTHER'],
    })
  })

  it('keeps the backend reason limit of 500 characters', () => {
    expect(MAX_SUBMISSION_REASON_LENGTH).toBe(500)
  })
})

describe('event registration review reasons', () => {
  it('offers presets for rejecting and waitlisting, starting with no reason, and none for approving', () => {
    expect(REGISTRATION_REVIEW_REASONS).toEqual({
      REJECT: ['NONE', 'EVENT_FULL', 'REQUIREMENTS_NOT_MET', 'DUPLICATE_REGISTRATION', 'OTHER'],
      WAITLIST: ['NONE', 'EVENT_FULL', 'CONFIRMING_AVAILABILITY', 'OTHER'],
    })
    expect(registrationReviewReasons('REJECT')).toBe(REGISTRATION_REVIEW_REASONS.REJECT)
    expect(registrationReviewReasons('WAITLIST')).toBe(REGISTRATION_REVIEW_REASONS.WAITLIST)
    expect(registrationReviewReasons('APPROVE')).toBeNull()
  })

  it('keeps the backend organizer note limit of 1000 characters', () => {
    expect(MAX_ORGANIZER_NOTE_LENGTH).toBe(1000)
  })
})

describe('presetReasonText', () => {
  it('sends the preset label for a preset reason and ignores a note typed earlier', () => {
    expect(presetReasonText('NOT_A_WINE', ' The photo is not of a wine ', 'Private draft', 500)).toBe('The photo is not of a wine')
  })

  it('sends the trimmed note for Other', () => {
    expect(presetReasonText('OTHER', 'Other', '  Label is from another winery  ', 500)).toBe('Label is from another winery')
  })

  it('returns an empty text for No reason, whatever was typed before', () => {
    expect(presetReasonText('NONE', 'No reason', 'Draft', 1000)).toBe('')
  })

  it('returns an empty text for Other without a note', () => {
    expect(presetReasonText('OTHER', 'Other', '   ', 500)).toBe('')
  })

  it('caps the text at the backend limit', () => {
    expect(presetReasonText('OTHER', 'Other', 'x'.repeat(600), 500)).toHaveLength(500)
  })
})

describe('registrationReviewDecision', () => {
  it('sends a preset reason as its code and free text only for Other or approvals', () => {
    expect(registrationReviewDecision('EVENT_FULL', 'ignored', 1000)).toEqual({ organizerNoteCode: 'EVENT_FULL' })
    expect(registrationReviewDecision('OTHER', '  Wrong date ', 1000)).toEqual({ organizerNote: 'Wrong date' })
    expect(registrationReviewDecision(null, ' See you ', 3)).toEqual({ organizerNote: 'See' })
    expect(registrationReviewDecision('NONE', 'ignored', 1000)).toEqual({})
    expect(registrationReviewDecision('OTHER', '   ', 1000)).toEqual({})
  })
})

describe('wine submission decision reason text', () => {
  const label = (code: string) => `label:${code}`

  it('translates a preset code and adds the note of Other', () => {
    expect(submissionDecisionReasonText('DUPLICATE_SUBMISSION', null, label)).toBe('label:DUPLICATE_SUBMISSION')
    expect(submissionDecisionReasonText('OTHER', ' Label from another winery ', label)).toBe('label:OTHER: Label from another winery')
    expect(submissionDecisionReasonText('OTHER', null, label)).toBe('label:OTHER')
  })

  it('shows the stored text of a decision made before reason codes, and nothing without either', () => {
    expect(submissionDecisionReasonText(null, 'Datos verificados', label)).toBe('Datos verificados')
    expect(submissionDecisionReasonText('UNKNOWN_CODE', 'Texto', label)).toBe('Texto')
    expect(submissionDecisionReasonText(null, '  ', label)).toBeNull()
  })
})
