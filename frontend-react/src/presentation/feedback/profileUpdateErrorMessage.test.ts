import { describe, expect, it } from 'vitest'
import type { TFunction } from 'i18next'
import { profileUpdateErrorMessage } from './profileUpdateErrorMessage'

const t = ((key: string) => key) as unknown as TFunction

describe('profileUpdateErrorMessage', () => {
  it('says the username is taken, the first name is required or the phone is invalid', () => {
    expect(profileUpdateErrorMessage({ status: 409, code: 'USERNAME_ALREADY_EXISTS', message: 'Username already exists' }, t))
      .toBe('auth.errors.usernameTaken')
    expect(profileUpdateErrorMessage({ status: 400, code: 'FIRST_NAME_REQUIRED', message: 'First name is required' }, t))
      .toBe('auth.firstNameRequired')
    expect(profileUpdateErrorMessage({ status: 400, code: 'INVALID_PHONE_NUMBER', message: 'bad' }, t)).toBe('contactPhone.invalid')
  })

  it('explains the field named in validation details instead of a generic error', () => {
    const error = { status: 400, code: 'E1001', message: 'Validation failed', details: [{ field: 'username', message: 'must match' }] }
    expect(profileUpdateErrorMessage(error, t)).toBe('auth.usernameInvalid')
    expect(profileUpdateErrorMessage({ ...error, details: [{ field: 'lastName', message: 'size' }] }, t)).toBe('auth.lastNameTooLong')
  })

  it('keeps known transport copy and falls back to the profile error otherwise', () => {
    expect(profileUpdateErrorMessage({ status: 0, code: 'NETWORK_ERROR', message: 'Network Error' }, t)).toBe('errors.api.network')
    expect(profileUpdateErrorMessage({ status: 400, code: 'E1001', message: 'x', details: [{ field: 'other', message: 'y' }] }, t))
      .toBe('profile.toastProfileError')
    expect(profileUpdateErrorMessage(new Error('boom'), t)).toBe('profile.toastProfileError')
  })
})
