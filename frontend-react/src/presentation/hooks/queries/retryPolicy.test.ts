import { expect, it } from 'vitest'
import { retryUnlessNotFound } from './retryPolicy'

it('retries a transient failure once and never a 404', () => {
  expect(retryUnlessNotFound(0, { status: 503, code: 'UNAVAILABLE', message: '' })).toBe(true)
  expect(retryUnlessNotFound(1, { status: 503, code: 'UNAVAILABLE', message: '' })).toBe(false)
  expect(retryUnlessNotFound(0, { status: 404, code: 'EVENT_NOT_FOUND', message: '' })).toBe(false)
})
