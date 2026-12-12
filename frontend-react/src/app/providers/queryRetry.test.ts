import { describe, expect, it } from 'vitest'
import { queryClient } from './queryClient'
import { shouldRetryQuery } from './queryRetry'

describe('query retry policy', () => {
  it.each([400, 401, 403, 404, 409, 410, 422])('never retries a %s answer: asking again gets the same answer', (status) => {
    expect(shouldRetryQuery(0, { status })).toBe(false)
  })

  it.each([
    ['a server failure', { status: 500 }],
    ['an unavailable server', { status: 503 }],
    ['a timeout', { status: 408 }],
    ['a rate limit', { status: 429 }],
    ['a network failure', { status: 0, code: 'NETWORK_ERROR' }],
    ['an unknown error', new Error('boom')],
  ])('retries %s once', (_label, error) => {
    expect(shouldRetryQuery(0, error)).toBe(true)
    expect(shouldRetryQuery(1, error)).toBe(false)
  })

  it('is the default policy of the shared query client', () => {
    expect(queryClient.getDefaultOptions().queries?.retry).toBe(shouldRetryQuery)
  })
})
