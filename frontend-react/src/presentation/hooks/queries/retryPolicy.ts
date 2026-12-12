import { normalizeError } from '@shared/utils/apiError'

/** Retries a failed read once, except a 404: a missing resource stays missing, so the page shows "not found". */
export function retryUnlessNotFound(failures: number, error: unknown): boolean {
  return failures < 1 && normalizeError(error).status !== 404
}
