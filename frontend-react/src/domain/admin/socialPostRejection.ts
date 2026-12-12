/**
 * Why an administrator rejects a social post (#556): one preset code, stored as is by the backend and translated where
 * it is shown. Only `OTHER` carries an optional detail of up to 500 characters.
 */

export const SOCIAL_POST_REJECT_REASONS = [
  'FACT_ERROR', 'CONFUSING', 'OFF_TONE', 'REPETITIVE', 'WEAK_VISUALS', 'WRONG_TIMING', 'OTHER',
] as const
export type SocialPostRejectReason = (typeof SOCIAL_POST_REJECT_REASONS)[number]

export const DEFAULT_SOCIAL_POST_REJECT_REASON: SocialPostRejectReason = 'FACT_ERROR'
export const MAX_SOCIAL_POST_REJECT_DETAIL_LENGTH = 500

/** What a rejection sends: the code and, only for `OTHER`, the trimmed detail (`null` when blank). */
export interface SocialPostRejection {
  reason: SocialPostRejectReason
  detail: string | null
}

export function toSocialPostRejection(reason: SocialPostRejectReason, note: string): SocialPostRejection {
  const detail = reason === 'OTHER' ? note.trim().slice(0, MAX_SOCIAL_POST_REJECT_DETAIL_LENGTH) : ''
  return { reason, detail: detail || null }
}

/** True for a preset code; a review stored before #556 may hold free text instead. */
export function isSocialPostRejectReason(value: string | null): value is SocialPostRejectReason {
  return SOCIAL_POST_REJECT_REASONS.some((reason) => reason === value)
}
