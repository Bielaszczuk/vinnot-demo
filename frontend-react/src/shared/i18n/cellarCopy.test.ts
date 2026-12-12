import { describe, expect, it } from 'vitest'
import esAR from './locales/es-AR.json'
import enUS from './locales/en-US.json'
import publicContent from '@domain/public/generated-content.json'

/** Every string of a locale tree, with its key path. */
function strings(tree: unknown, path = ''): [string, string][] {
  if (typeof tree === 'string') return [[path, tree]]
  if (tree && typeof tree === 'object') return Object.entries(tree).flatMap(([key, value]) => strings(value, path ? `${path}.${key}` : key))
  return []
}

describe('cellar wording', () => {
  it('calls the cellar "Bodega" in Spanish, as the app does, and never "cava"', () => {
    expect(strings(esAR).filter(([, text]) => /\bcavas?\b/i.test(text))).toEqual([])
    expect(esAR.social.cellarTitle).toBe('Bodega')
  })

  it('keeps "Cellar" in English', () => {
    expect(enUS.social.cellarTitle).toBe('Cellar')
  })

  it('uses the same word in the public help, privacy and about pages; the versioned terms keep their text', () => {
    const pages = publicContent.pages.filter((page) => page.slug !== 'terms')
    expect(pages.flatMap((page) => strings(page.sections.map((section) => section.body.es)))
      .filter(([, text]) => /\bcavas?\b/i.test(text))).toEqual([])
  })
})
