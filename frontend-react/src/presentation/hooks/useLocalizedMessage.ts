import { useCallback, useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { TFunction } from 'i18next'

/** A message described by how to translate it, so it follows the current interface language. */
export type LocalizedMessage = (t: TFunction) => string

/**
 * State for a user-facing message that stays in the interface language: it keeps how to translate the
 * message, not the translated text, so switching the language also switches messages already shown.
 */
export function useLocalizedMessage(initial: LocalizedMessage | null = null) {
  const { t } = useTranslation()
  const [message, setMessageState] = useState<LocalizedMessage | null>(() => initial)
  const setMessage = useCallback((next: LocalizedMessage | null) => setMessageState(() => next), [])
  return [message ? message(t) : null, setMessage] as const
}
