import { describe, expect, it } from 'vitest'
import {
  catalogChoiceKind,
  catalogSuggestionApproval,
  catalogSuggestionProposal,
  catalogSuggestionSourceLabel,
  mapCatalogSuggestionFromRaw,
  requiresCatalogChoice,
  type CatalogSuggestion,
} from './catalogSuggestion'

const raw = {
  id: 's-1', wineId: 'w-1', wineName: 'Gran Reserva', wineryName: 'Famiglia Furfaro',
  field: 'REGION', proposedValue: 'Valle de Uco', proposedValues: ['Valle de Uco'], confidence: 'HIGH',
  status: 'PENDING', catalogMatch: { id: 'r-1', name: 'Valle de Uco' }, createdAt: '2026-11-17T10:00:00Z', reviewedAt: null,
}

function suggestion(overrides: Partial<CatalogSuggestion> = {}): CatalogSuggestion {
  return { ...mapCatalogSuggestionFromRaw(raw)!, ...overrides }
}

describe('catalog suggestion mapping', () => {
  it('maps a pending suggestion and keeps a missing winery as null', () => {
    expect(mapCatalogSuggestionFromRaw({ ...raw, wineryName: null })).toEqual({
      id: 's-1', wineId: 'w-1', wineName: 'Gran Reserva', wineryName: null,
      field: 'REGION', proposedValue: 'Valle de Uco', proposedValues: ['Valle de Uco'], confidence: 'HIGH',
      catalogMatch: { id: 'r-1', name: 'Valle de Uco' }, createdAt: '2026-11-17T10:00:00Z',
      proposedComposition: null, proposedAltitude: null, sources: [],
    })
  })

  it('maps the composition of a grapes suggestion, the range of an altitude suggestion and the verified sources', () => {
    const grapes = mapCatalogSuggestionFromRaw({
      ...raw, field: 'GRAPES', proposedValue: 'Merlot', proposedValues: ['Merlot', 'Pinot Noir'],
      proposedComposition: [{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: 30 }],
      sources: [{ url: 'https://www.patagonianwines.com/red-blend', title: 'Red Blend' }, { url: 'https://vinos.ar/p', title: null }],
    })
    expect(grapes?.proposedComposition).toEqual([{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: 30 }])
    expect(grapes?.sources).toEqual([
      { url: 'https://www.patagonianwines.com/red-blend', title: 'Red Blend' },
      { url: 'https://vinos.ar/p', title: null },
    ])
    const altitude = mapCatalogSuggestionFromRaw({
      ...raw, field: 'ALTITUDE', proposedValue: '1100-1300', proposedValues: [], proposedAltitude: { minMeters: 1100, maxMeters: 1300 },
    })
    expect(altitude).toMatchObject({ field: 'ALTITUDE', proposedAltitude: { minMeters: 1100, maxMeters: 1300 } })
  })

  it('drops sources that are not web pages, so a link never runs a script', () => {
    const mapped = mapCatalogSuggestionFromRaw({
      ...raw,
      sources: [{ url: 'javascript:alert(1)', title: 'x' }, { url: 'not a url', title: null }, { url: 'http://bodega.com', title: '  ' }],
    })
    expect(mapped?.sources).toEqual([{ url: 'http://bodega.com', title: null }])
  })

  it('leaves out suggestions whose field or confidence this build does not know', () => {
    expect(mapCatalogSuggestionFromRaw({ ...raw, field: 'WINERY' })).toBeNull()
    expect(mapCatalogSuggestionFromRaw({ ...raw, confidence: 'LOW' })).toBeNull()
  })

  it('reads a missing value list or match as empty', () => {
    const mapped = mapCatalogSuggestionFromRaw({ ...raw, proposedValues: undefined, catalogMatch: undefined })
    expect(mapped?.proposedValues).toEqual([])
    expect(mapped?.catalogMatch).toBeNull()
  })
})

describe('catalog suggestion review rules', () => {
  it('shows every proposed grape and the single proposed region or country', () => {
    expect(catalogSuggestionProposal(suggestion({ field: 'GRAPES', proposedValue: 'Malbec', proposedValues: ['Malbec', 'Cabernet Franc'] })))
      .toBe('Malbec, Cabernet Franc')
    expect(catalogSuggestionProposal(suggestion({ proposedValues: [] }))).toBe('Valle de Uco')
  })

  it('shows the grapes with their percents and the altitude range in the reader language', () => {
    expect(catalogSuggestionProposal(suggestion({
      field: 'GRAPES', proposedValues: ['Merlot', 'Pinot Noir'],
      proposedComposition: [{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: null }],
    }), 'es-AR')).toBe('70% Merlot, Pinot Noir')
    const altitude = suggestion({ field: 'ALTITUDE', proposedValue: '1100', proposedValues: [], proposedAltitude: { minMeters: 1100, maxMeters: 1300 } })
    expect(catalogSuggestionProposal(altitude, 'es-AR')).toBe('1.100–1.300 m')
    expect(catalogSuggestionProposal({ ...altitude, proposedAltitude: { minMeters: 1200, maxMeters: 1200 } }, 'en-US')).toBe('1,200 m')
    expect(catalogSuggestionProposal({ ...altitude, proposedAltitude: null }, 'es-AR')).toBe('1100')
  })

  it('names a source by its title, else by its site', () => {
    expect(catalogSuggestionSourceLabel({ url: 'https://www.patagonianwines.com/red-blend', title: 'Red Blend 70/30' })).toBe('Red Blend 70/30')
    expect(catalogSuggestionSourceLabel({ url: 'https://www.patagonianwines.com/red-blend', title: null })).toBe('patagonianwines.com')
    expect(catalogSuggestionSourceLabel({ url: 'https://vinos.ar/p', title: null })).toBe('vinos.ar')
  })

  it('picks regions and countries from the catalog, never grapes', () => {
    expect(catalogChoiceKind(suggestion({ field: 'GRAPES' }))).toBeNull()
    expect(catalogChoiceKind(suggestion({ field: 'REGION' }))).toBe('REGION')
    expect(catalogChoiceKind(suggestion({ field: 'COUNTRY' }))).toBe('COUNTRY')
    expect(catalogChoiceKind(suggestion({ field: 'ALTITUDE' }))).toBeNull()
  })

  it('asks for a catalog choice only when a region or country has no catalog match', () => {
    expect(requiresCatalogChoice(suggestion())).toBe(false)
    expect(requiresCatalogChoice(suggestion({ catalogMatch: null }))).toBe(true)
    expect(requiresCatalogChoice(suggestion({ field: 'COUNTRY', catalogMatch: null }))).toBe(true)
    expect(requiresCatalogChoice(suggestion({ field: 'GRAPES', catalogMatch: null }))).toBe(false)
  })

  it('approves without a catalog id when matched, requires one when unmatched and never sends one for grapes', () => {
    expect(catalogSuggestionApproval(suggestion(), null)).toEqual({ catalogId: null })
    expect(catalogSuggestionApproval(suggestion(), 'r-2')).toEqual({ catalogId: 'r-2' })
    expect(catalogSuggestionApproval(suggestion({ catalogMatch: null }), null)).toBeNull()
    expect(catalogSuggestionApproval(suggestion({ catalogMatch: null }), 'r-2')).toEqual({ catalogId: 'r-2' })
    expect(catalogSuggestionApproval(suggestion({ field: 'GRAPES', catalogMatch: null }), 'g-1')).toEqual({ catalogId: null })
  })

  it('approves an altitude with no catalog choice', () => {
    const altitude = suggestion({ field: 'ALTITUDE', catalogMatch: null })
    expect(requiresCatalogChoice(altitude)).toBe(false)
    expect(catalogSuggestionApproval(altitude, null)).toEqual({ catalogId: null })
    expect(catalogSuggestionApproval(altitude, 'r-2')).toEqual({ catalogId: null })
  })
})
