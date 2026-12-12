import { describe, expect, it } from 'vitest'
import { accountLocaleUpToDate, toPreferredLanguage } from './accountLocale'

describe('toPreferredLanguage', () => {
  it('maps interface locales to the account language stored by the backend', () => {
    expect(toPreferredLanguage('en-US')).toBe('en')
    expect(toPreferredLanguage('EN')).toBe('en')
    expect(toPreferredLanguage('es-AR')).toBe('es')
  })

  it('falls back to Spanish for unknown or missing locales', () => {
    expect(toPreferredLanguage('pt-BR')).toBe('es')
    expect(toPreferredLanguage('')).toBe('es')
    expect(toPreferredLanguage(undefined)).toBe('es')
  })
})

describe('accountLocaleUpToDate', () => {
  it('is up to date only when the stored language and time zone match the interface and browser', () => {
    expect(accountLocaleUpToDate({ preferredLanguage: 'en', timezone: 'Europe/Madrid' }, 'en-US', 'Europe/Madrid')).toBe(true)
    expect(accountLocaleUpToDate({ preferredLanguage: 'en', timezone: 'Europe/Madrid' }, 'es-AR', 'Europe/Madrid')).toBe(false)
    expect(accountLocaleUpToDate({ preferredLanguage: 'en', timezone: 'UTC' }, 'en-US', 'Europe/Madrid')).toBe(false)
    expect(accountLocaleUpToDate({ preferredLanguage: 'es', timezone: null }, 'es-AR', undefined)).toBe(true)
    expect(accountLocaleUpToDate({}, 'es-AR', undefined)).toBe(false)
  })
})
