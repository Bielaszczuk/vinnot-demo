import { expect, it } from 'vitest'
import { localDateTimeToIso, toDatetimeLocal } from './dateTime'

it('formats a date as a local datetime-local value', () => {
  expect(toDatetimeLocal(new Date(2027, 1, 3, 9, 5))).toBe('2027-02-03T09:05')
  expect(toDatetimeLocal(new Date(2027, 1, 3, 9, 5).toISOString())).toBe('2027-02-03T09:05')
})

it('returns an empty value for a missing or invalid date', () => {
  expect(toDatetimeLocal(null)).toBe('')
  expect(toDatetimeLocal(undefined)).toBe('')
  expect(toDatetimeLocal('not a date')).toBe('')
})

it('round-trips through the ISO conversion', () => {
  const value = '2027-02-03T09:05'
  expect(toDatetimeLocal(localDateTimeToIso(value))).toBe(value)
})
