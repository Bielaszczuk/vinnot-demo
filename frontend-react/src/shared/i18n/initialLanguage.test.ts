import { describe, expect, it } from 'vitest'
import { resolveInitialLanguage } from './initialLanguage'

describe('initial interface language', () => {
  it('keeps a stored choice first, whatever the browser prefers', () => {
    expect(resolveInitialLanguage('en-US', ['es-AR'])).toBe('en-US')
    expect(resolveInitialLanguage('es-AR', ['en-GB'])).toBe('es-AR')
  })

  it('starts from the first browser language Vinnot supports when nothing is stored', () => {
    expect(resolveInitialLanguage(null, ['en-GB', 'es-ES'])).toBe('en-US')
    expect(resolveInitialLanguage(null, ['fr-FR', 'es-MX', 'en-US'])).toBe('es-AR')
    expect(resolveInitialLanguage(undefined, ['EN'])).toBe('en-US')
  })

  it('falls back to Spanish (Argentina) when no browser language matches or a stored value is unknown', () => {
    expect(resolveInitialLanguage(null, ['fr-FR', 'de'])).toBe('es-AR')
    expect(resolveInitialLanguage(null, [])).toBe('es-AR')
    expect(resolveInitialLanguage('pt-BR', ['en-US'])).toBe('en-US')
  })
})
