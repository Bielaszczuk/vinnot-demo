import { describe, expect, it } from 'vitest'
import {
  DEFAULT_SOCIAL_POST_REJECT_REASON,
  MAX_SOCIAL_POST_REJECT_DETAIL_LENGTH,
  SOCIAL_POST_REJECT_REASONS,
  isSocialPostRejectReason,
  toSocialPostRejection,
} from './socialPostRejection'

describe('social post rejection', () => {
  it('offers the backend preset codes, with Other last and the first one preselected', () => {
    expect(SOCIAL_POST_REJECT_REASONS).toEqual(['FACT_ERROR', 'CONFUSING', 'OFF_TONE', 'REPETITIVE', 'WEAK_VISUALS', 'WRONG_TIMING', 'OTHER'])
    expect(DEFAULT_SOCIAL_POST_REJECT_REASON).toBe('FACT_ERROR')
  })

  it('sends a preset code alone and never a detail outside Other', () => {
    expect(toSocialPostRejection('CONFUSING', 'ignored text')).toEqual({ reason: 'CONFUSING', detail: null })
  })

  it('keeps the trimmed detail of Other, drops a blank one and caps it at 500 characters', () => {
    expect(toSocialPostRejection('OTHER', '  Dates are wrong  ')).toEqual({ reason: 'OTHER', detail: 'Dates are wrong' })
    expect(toSocialPostRejection('OTHER', '   ')).toEqual({ reason: 'OTHER', detail: null })
    expect(toSocialPostRejection('OTHER', 'x'.repeat(520)).detail).toHaveLength(MAX_SOCIAL_POST_REJECT_DETAIL_LENGTH)
  })

  it('tells a preset code from the free text stored before presets existed', () => {
    expect(isSocialPostRejectReason('OFF_TONE')).toBe(true)
    expect(isSocialPostRejectReason('Tono')).toBe(false)
    expect(isSocialPostRejectReason(null)).toBe(false)
  })
})
