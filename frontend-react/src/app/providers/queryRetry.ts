/** Times a failed read is asked again before its error state is shown. */
const MAX_QUERY_RETRIES = 1

/** A request timeout or a rate limit may pass; any other client error gets the same answer on every try. */
const TRANSIENT_CLIENT_STATUSES = new Set([408, 429])

function isDefinitiveClientError(error: unknown): boolean {
  if (!error || typeof error !== 'object') return false
  const { status } = error as { status?: unknown }
  return typeof status === 'number' && status >= 400 && status < 500 && !TRANSIENT_CLIENT_STATUSES.has(status)
}

/** React Query retry policy: a malformed id or a missing resource is shown at once instead of being asked twice. */
export function shouldRetryQuery(failureCount: number, error: unknown): boolean {
  return failureCount < MAX_QUERY_RETRIES && !isDefinitiveClientError(error)
}
