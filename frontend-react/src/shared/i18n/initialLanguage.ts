export const supportedLanguages = ['es-AR', 'en-US'] as const
export type SupportedLanguage = (typeof supportedLanguages)[number]

export const defaultLanguage: SupportedLanguage = 'es-AR'

export function isSupportedLanguage(value: string | null | undefined): value is SupportedLanguage {
  return supportedLanguages.includes(value as SupportedLanguage)
}

/** Maps a browser language tag (`es-MX`, `en`, `EN-gb`) to the interface language it belongs to, if any. */
function supportedFor(tag: string): SupportedLanguage | null {
  const base = tag.toLowerCase().split('-')[0]
  if (base === 'es') return 'es-AR'
  if (base === 'en') return 'en-US'
  return null
}

/**
 * First interface language: the stored choice when there is one, otherwise the first browser language
 * (`navigator.languages`, in preference order) Vinnot supports, otherwise Spanish (Argentina).
 */
export function resolveInitialLanguage(stored: string | null | undefined, browserLanguages: readonly string[]): SupportedLanguage {
  if (isSupportedLanguage(stored)) return stored
  for (const tag of browserLanguages) {
    const language = supportedFor(tag)
    if (language) return language
  }
  return defaultLanguage
}
