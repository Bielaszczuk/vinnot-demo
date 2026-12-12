/**
 * Wine submission decision form model: typed corrections, validation and the
 * request sent to `POST /admin/wine-submissions/{id}/decision`.
 *
 * Field names and the empty-means-unchanged rule match the backend request
 * (`WineSubmissionDecisionRequest`); errors are translation keys.
 */

import type {
  AdminWineSubmissionDecision,
  AdminWineSubmissionDecisionInput,
} from '@domain/admin/admin.types'
import { MAX_SUBMISSION_REASON_LENGTH, OTHER_REASON } from '@domain/admin/moderationReasons'
import { normalizeError } from '@shared/utils/apiError'
import { apiErrorKey } from '@/presentation/feedback/apiErrorMessage'

/** Corrections applied before publishing; an empty value keeps what the user submitted. */
export interface SubmissionCatalogOverrides {
  wineName: string
  wineryName: string
  /** Wine type API code (for example `RED`). */
  wineType: string
  vintage: string
  grapes: string[]
  country: string
  region: string
  alcoholContent: string
}

export type SubmissionOverrideField = keyof SubmissionCatalogOverrides

export const EMPTY_SUBMISSION_OVERRIDES: SubmissionCatalogOverrides = {
  wineName: '', wineryName: '', wineType: '', vintage: '', grapes: [],
  country: '', region: '', alcoholContent: '',
}

export type SubmissionDecisionErrors = Partial<Record<'reason' | 'targetWine' | 'alcoholContent', string>>

interface DecisionDraft {
  decision: AdminWineSubmissionDecision
  reasonCode: string
  /** Typed under `OTHER`; ignored for every other preset. */
  note: string
  targetWineId: string | null
  overrides: SubmissionCatalogOverrides
}

/** Parses a decimal typed with a dot or a comma; `null` when it is not a number. */
function parseDecimal(value: string): number | null {
  const parsed = Number(value.trim().replace(',', '.'))
  return Number.isFinite(parsed) ? parsed : null
}

/** Validates the draft; typed corrections are only checked for an approval, the only decision that sends them. */
export function validateSubmissionDecision({ decision, targetWineId, overrides }: DecisionDraft): SubmissionDecisionErrors {
  const errors: SubmissionDecisionErrors = {}
  if (decision === 'MERGE_EXISTING' && !targetWineId) errors.targetWine = 'admin.submissions.errors.targetWineRequired'
  if (decision === 'APPROVE_NEW' && overrides.alcoholContent.trim()) {
    const alcohol = parseDecimal(overrides.alcoholContent)
    if (alcohol === null || alcohol < 0 || alcohol > 100) errors.alcoholContent = 'admin.submissions.errors.alcoholRange'
  }
  return errors
}

const textOrUndefined = (value: string) => value.trim() || undefined

function numberOrUndefined(value: string): number | undefined {
  return value.trim() ? parseDecimal(value) ?? undefined : undefined
}

/** Corrections only travel with an approval; other decisions never send (or validate) them. */
export function toSubmissionDecisionInput({ decision, reasonCode, note, targetWineId, overrides: typed }: DecisionDraft): AdminWineSubmissionDecisionInput {
  const overrides = decision === 'APPROVE_NEW' ? typed : EMPTY_SUBMISSION_OVERRIDES
  const grapes = overrides.grapes.map((grape) => grape.trim()).filter(Boolean)
  return {
    decision,
    reasonCode,
    // The note travels only with Other, trimmed and capped; Other without a note is allowed.
    note: reasonCode === OTHER_REASON ? textOrUndefined(note.slice(0, MAX_SUBMISSION_REASON_LENGTH)) : undefined,
    targetWineId: decision === 'MERGE_EXISTING' && targetWineId ? targetWineId : undefined,
    wineName: textOrUndefined(overrides.wineName),
    wineryName: textOrUndefined(overrides.wineryName),
    wineType: textOrUndefined(overrides.wineType),
    vintage: numberOrUndefined(overrides.vintage),
    grapes: grapes.length > 0 ? grapes : undefined,
    country: textOrUndefined(overrides.country),
    region: textOrUndefined(overrides.region),
    alcoholContent: numberOrUndefined(overrides.alcoholContent),
  }
}

const DECISION_ERROR_KEYS: Record<string, string> = {
  SUBMISSION_CATALOG_DATA_INCOMPLETE: 'admin.submissions.errors.catalogIncomplete',
  SUBMISSION_IMAGE_REQUIRED: 'admin.submissions.errors.imageRequired',
  INVALID_SUBMISSION_TRANSITION: 'admin.submissions.errors.alreadyReviewed',
  NOT_FOUND: 'admin.submissions.errors.notFound',
}

/** True when the backend refused the reason code (400 `E1001` on field `reasonCode`). */
export function isReasonCodeRefusal(error: unknown): boolean {
  if (typeof error !== 'object' || error === null) return false
  const { code, details } = normalizeError(error)
  return code === 'E1001' && Object.keys(details ?? {}).includes('reasonCode')
}

/** Translation key for a failed decision: submission codes first, then the shared API copy. */
export function submissionDecisionErrorKey(error: unknown): string {
  if (isReasonCodeRefusal(error)) return 'admin.submissions.errors.reasonInvalid'
  const code = typeof error === 'object' && error !== null ? normalizeError(error).code : undefined
  return (code && DECISION_ERROR_KEYS[code]) || apiErrorKey(error) || 'admin.submissions.decisionError'
}
