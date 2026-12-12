import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import esAR from './locales/es-AR.json'
import enUS from './locales/en-US.json'

const storageKey = 'vinnot.language.v1'

async function loadI18nModule() {
  vi.resetModules()
  const module = await import('./index')
  await module.i18nReady
  return module
}

async function loadI18n() {
  return (await loadI18nModule()).default
}

function leafKeys(node: Record<string, unknown>, prefix = ''): string[] {
  return Object.entries(node).flatMap(([key, value]) =>
    value && typeof value === 'object' ? leafKeys(value as Record<string, unknown>, `${prefix}${key}.`) : [`${prefix}${key}`])
}

describe('i18n language preference', () => {
  beforeEach(() => {
    localStorage.clear()
    document.documentElement.lang = 'en'
    // A Spanish-speaking browser unless a test says otherwise (jsdom reports en-US).
    vi.spyOn(navigator, 'languages', 'get').mockReturnValue(['es-AR'])
  })
  afterEach(() => vi.restoreAllMocks())

  it('starts in the browser language when nothing was chosen', async () => {
    vi.spyOn(navigator, 'languages', 'get').mockReturnValue(['en-GB', 'es-ES'])
    const i18n = await loadI18n()
    expect(i18n.language).toBe('en-US')
    expect(document.documentElement.lang).toBe('en-US')
  })

  it('starts in es-AR when no browser language is supported', async () => {
    vi.spyOn(navigator, 'languages', 'get').mockReturnValue(['fr-FR'])
    expect((await loadI18n()).language).toBe('es-AR')
  })

  it('starts in es-AR and declares it on <html> when nothing was chosen', async () => {
    const i18n = await loadI18n()
    expect(i18n.language).toBe('es-AR')
    expect(document.documentElement.lang).toBe('es-AR')
  })

  it('keeps the chosen language across a re-init and syncs <html lang>', async () => {
    const first = await loadI18n()
    await first.changeLanguage('en-US')
    expect(document.documentElement.lang).toBe('en-US')
    expect(localStorage.getItem(storageKey)).toBe('en-US')

    document.documentElement.lang = 'es-AR'
    const second = await loadI18n()
    expect(second.language).toBe('en-US')
    expect(document.documentElement.lang).toBe('en-US')
  })

  it('ignores an unsupported stored language', async () => {
    localStorage.setItem(storageKey, 'fr-FR')
    const i18n = await loadI18n()
    expect(i18n.language).toBe('es-AR')
    expect(document.documentElement.lang).toBe('es-AR')
  })

  it('falls back to es-AR and still switches when storage is blocked', async () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => { throw new Error('blocked') })
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('blocked') })
    const i18n = await loadI18n()
    expect(i18n.language).toBe('es-AR')
    await i18n.changeLanguage('en-US')
    expect(i18n.language).toBe('en-US')
    expect(document.documentElement.lang).toBe('en-US')
  })
})

describe('lazy locale loading', () => {
  beforeEach(() => {
    localStorage.clear()
    vi.spyOn(navigator, 'languages', 'get').mockReturnValue(['es-AR'])
  })
  afterEach(() => vi.restoreAllMocks())

  it('downloads only the active language before the first render', async () => {
    const { default: i18n } = await loadI18nModule()
    expect(i18n.hasResourceBundle('es-AR', 'translation')).toBe(true)
    expect(i18n.hasResourceBundle('en-US', 'translation')).toBe(false)
    expect(i18n.t('auth.login')).toBe(esAR.auth.login)
  })

  it('loads the other language when the visitor switches to it', async () => {
    const { default: i18n } = await loadI18nModule()
    await i18n.changeLanguage('en-US')
    expect(i18n.hasResourceBundle('en-US', 'translation')).toBe(true)
    expect(i18n.t('auth.login')).toBe(enUS.auth.login)
  })

  it('keeps the same keys in both locales, so no fallback language is needed', () => {
    expect(leafKeys(enUS).sort()).toEqual(leafKeys(esAR).sort())
  })
})

describe('registration wording shared with the app', () => {
  it('speaks of an event registration, not an account sign-up or a booking', () => {
    expect(esAR.events.registerError).toBe('No pudimos completar la inscripción. Intentá de nuevo.')
    expect(enUS.events.registerError).toBe("We couldn't complete the registration. Please try again.")
    expect(esAR.community.errors.reportLimit).toMatch(/denuncias/)
    const booking = Object.values(esAR.eventBooking).join(' ')
    expect(booking).not.toMatch(/\breserva\b/i)
    expect(Object.values(enUS.eventBooking).join(' ')).not.toMatch(/\breservation\b/i)
  })
})

describe('review order wording', () => {
  it('names the order by likes, which is what the popular filter sorts by', () => {
    expect(esAR.reviews.sortPopular).toBe('Con más me gusta')
    expect(enUS.reviews.sortPopular).toBe('Most liked')
  })
})

describe('locale hygiene', () => {
  it('keeps no stray top-level entries that only echo their own key', () => {
    for (const copy of [esAR, enUS]) {
      const echoes = Object.entries(copy).filter(([key, value]) => value === key)
      expect(echoes).toEqual([])
    }
  })
})
