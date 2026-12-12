import type { InternalAxiosRequestConfig } from 'axios'

/**
 * Accept-Language for API requests: the backend localizes some texts (such as reason labels) from it.
 * The app layer injects a getter of the current app language, so the header follows a language switch
 * without the transport depending on i18n.
 */
let languageGetter: (() => string | undefined) | undefined

export function configureHttpLanguage(getLanguage: (() => string | undefined) | undefined): void {
  languageGetter = getLanguage
}

/** The API language of an app language: en-US → en; es-AR and anything else → es. */
export function apiLanguage(language: string | undefined): 'es' | 'en' {
  return language?.toLowerCase().startsWith('en') ? 'en' : 'es'
}

/** Request interceptor shared by every axios instance that calls the API. */
export function withAcceptLanguage(config: InternalAxiosRequestConfig): InternalAxiosRequestConfig {
  if (languageGetter) config.headers.set('Accept-Language', apiLanguage(languageGetter()))
  return config
}
