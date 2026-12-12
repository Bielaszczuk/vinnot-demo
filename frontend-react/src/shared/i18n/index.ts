/**
 * i18n configuration for react-i18next
 *
 * First language: the stored choice, otherwise the first browser language
 * (`navigator.languages`) mapped to es-AR or en-US, otherwise es-AR (Spanish —
 * Argentina). The visitor's choice is persisted and mirrored on <html lang> so
 * assistive technology announces the page in the right language.
 *
 * Each locale file is its own chunk: only the active language is downloaded,
 * and switching language fetches the other one before the interface changes.
 * The app waits for `i18nReady` before its first render, so no raw key shows.
 * Both locales carry the same keys (checked by i18n.test.ts), so no fallback
 * language has to be loaded next to the active one.
 */

import i18n, { type BackendModule, type ResourceKey } from 'i18next'
import { initReactI18next } from 'react-i18next'
import { languagePreferenceStorage } from '@infrastructure/storage/languagePreference.storage'

import { isSupportedLanguage, resolveInitialLanguage, supportedLanguages, type SupportedLanguage } from './initialLanguage'

export const defaultNS = 'translation' as const
export { supportedLanguages, type SupportedLanguage }

function syncDocumentLanguage(language: SupportedLanguage) {
  if (typeof document !== 'undefined') document.documentElement.lang = language
}

const localeLoaders: Record<SupportedLanguage, () => Promise<{ default: ResourceKey }>> = {
  'es-AR': () => import('./locales/es-AR.json'),
  'en-US': () => import('./locales/en-US.json'),
}

/** i18next backend that resolves a supported language to its lazily imported locale file. */
const lazyLocaleBackend: BackendModule = {
  type: 'backend',
  init() {},
  read(language, _namespace, callback) {
    if (!isSupportedLanguage(language)) {
      callback(null, {})
      return
    }
    localeLoaders[language]().then(
      (module) => callback(null, module.default),
      (error: Error) => callback(error, false),
    )
  },
}

const browserLanguages = typeof navigator === 'undefined' ? [] : navigator.languages ?? [navigator.language]
const initialLanguage = resolveInitialLanguage(languagePreferenceStorage.read(), browserLanguages)

/** Resolves once the initial language is loaded; render the app after it. */
export const i18nReady: Promise<unknown> = i18n.use(lazyLocaleBackend).use(initReactI18next).init({
  lng: initialLanguage,
  supportedLngs: [...supportedLanguages],
  load: 'currentOnly',
  initAsync: false,
  fallbackLng: false,
  defaultNS,
  ns: [defaultNS],
  interpolation: {
    escapeValue: false, // React already escapes
  },
  react: {
    useSuspense: false,
  },
})
syncDocumentLanguage(initialLanguage)

// Listen only after the initial load, so the default language is never persisted as a choice.
void i18nReady.then(() => i18n.on('languageChanged', handleLanguageChanged))

function handleLanguageChanged(language: string) {
  if (!isSupportedLanguage(language)) return
  languagePreferenceStorage.write(language)
  syncDocumentLanguage(language)
}

export default i18n

