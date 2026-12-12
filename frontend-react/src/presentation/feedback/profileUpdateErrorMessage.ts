import type { TFunction } from 'i18next'
import { normalizeError } from '@shared/utils/apiError'
import { apiErrorKey } from './apiErrorMessage'

const MESSAGES_BY_CODE: Record<string, string> = {
  USERNAME_ALREADY_EXISTS: 'auth.errors.usernameTaken',
  FIRST_NAME_REQUIRED: 'auth.firstNameRequired',
  INVALID_PHONE_NUMBER: 'contactPhone.invalid',
}

/** Field rejected by validation (`E1001` / `INVALID_REQUEST` details) → the copy that explains that field. */
const MESSAGES_BY_FIELD: Record<string, string> = {
  username: 'auth.usernameInvalid',
  firstName: 'auth.firstNameRequired',
  lastName: 'auth.lastNameTooLong',
  phoneNumber: 'contactPhone.invalid',
}

/** Localized copy for a failed profile save: the field or rule that failed, never the server text. */
export function profileUpdateErrorMessage(error: unknown, t: TFunction): string {
  const { code, details } = normalizeError(error)
  const byCode = MESSAGES_BY_CODE[code]
  if (byCode) return t(byCode)
  const field = Object.keys(details ?? {}).find((name) => name in MESSAGES_BY_FIELD)
  if (field) return t(MESSAGES_BY_FIELD[field]!)
  const known = apiErrorKey(error)
  return t(known && known !== 'errors.api.validation' ? known : 'profile.toastProfileError')
}
