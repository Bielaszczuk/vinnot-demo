import { act, renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { CatalogSuggestion } from '@domain/admin/catalogSuggestion'
import { useAdminCatalogSuggestionsViewModel } from './useAdminCatalogSuggestionsViewModel'

const mocks = vi.hoisted(() => ({
  toast: vi.fn(),
  decide: vi.fn(),
  items: [] as unknown[],
  totalItems: 0,
}))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
// The refusal mapping itself is covered by the service tests; here an error names its refusal directly.
vi.mock('@services/adminCatalogSuggestions.service', () => ({
  catalogSuggestionRefusal: (error: { refusal?: string }) => error.refusal ?? null,
}))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))
vi.mock('@hooks/queries/admin/useAdminCatalogSuggestions', () => ({
  useAdminCatalogSuggestions: () => ({
    data: { items: mocks.items, totalItems: mocks.totalItems }, isLoading: false, isError: false, refetch: vi.fn(),
  }),
  useDecideAdminCatalogSuggestion: () => ({ mutateAsync: mocks.decide, isPending: false }),
}))
vi.mock('@hooks/queries/wine/useCountries', () => ({
  useCountries: () => ({ data: [{ id: 'ar', code: 'AR', name: 'Argentina' }, { id: 'cl', code: 'CL', name: 'Chile' }] }),
}))
vi.mock('@hooks/queries/wine/useRegions', () => ({
  useRegions: () => ({ data: [
    { id: 'uco', name: 'Valle de Uco', countryId: 'ar', countryCode: 'AR', countryName: 'Argentina' },
    { id: 'maipo', name: 'Maipo', countryId: 'cl', countryCode: 'CL', countryName: 'Chile' },
  ] }),
}))

const base: CatalogSuggestion = {
  id: 'region-matched', wineId: 'w-1', wineName: 'Gran Reserva', wineryName: 'Famiglia Furfaro', field: 'REGION',
  proposedValue: 'Valle de Uco', proposedValues: ['Valle de Uco'], confidence: 'HIGH',
  catalogMatch: { id: 'uco', name: 'Valle de Uco' }, createdAt: '2026-11-17T10:00:00Z',
  proposedComposition: null, proposedAltitude: null, sources: [{ url: 'https://bodega.com', title: null }],
}
const matched = base
const unmatched: CatalogSuggestion = { ...base, id: 'country-unmatched', field: 'COUNTRY', proposedValue: 'Argentina', catalogMatch: null }
const regionUnmatched: CatalogSuggestion = { ...base, id: 'region-unmatched', catalogMatch: null }
const grapes: CatalogSuggestion = { ...base, id: 'grapes', field: 'GRAPES', proposedValue: 'Malbec', proposedValues: ['Malbec'], catalogMatch: null }

const refused = (refusal: string) => Object.assign(new Error('refused'), { refusal })

function render() {
  return renderHook(useAdminCatalogSuggestionsViewModel)
}

describe('catalog suggestion review', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.decide.mockResolvedValue(undefined)
    mocks.items = [matched, unmatched, regionUnmatched, grapes]
    mocks.totalItems = 45
  })

  it('lists the pending suggestions with the page count', () => {
    const { result } = render()
    expect(result.current.suggestions.map((item) => item.id)).toEqual(['region-matched', 'country-unmatched', 'region-unmatched', 'grapes'])
    expect(result.current.totalPages).toBe(3)
  })

  it('approves a matched suggestion right away and removes its row', async () => {
    const { result } = render()
    await act(() => result.current.approve(matched))
    expect(mocks.decide).toHaveBeenCalledWith({ id: 'region-matched', decision: 'APPROVE', catalogId: null })
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'success', message: 'admin.catalogSuggestions.approved' })
    expect(result.current.suggestions.map((item) => item.id)).not.toContain('region-matched')
  })

  it('goes back one page after deciding the last row of a later page', async () => {
    mocks.items = [matched]
    const { result } = render()
    act(() => result.current.setPage(2))
    await act(() => result.current.reject(matched))
    expect(result.current.page).toBe(1)
  })

  it('approves an altitude without a catalog choice', async () => {
    const altitude: CatalogSuggestion = {
      ...base, id: 'altitude', field: 'ALTITUDE', proposedValues: [], catalogMatch: null, proposedAltitude: { minMeters: 1100, maxMeters: 1300 },
    }
    const { result } = render()
    await act(() => result.current.approve(altitude))
    expect(result.current.choice).toBeNull()
    expect(mocks.decide).toHaveBeenCalledWith({ id: 'altitude', decision: 'APPROVE', catalogId: null })
  })

  it('approves grapes without a catalog choice', async () => {
    const { result } = render()
    await act(() => result.current.approve(grapes))
    expect(result.current.choice).toBeNull()
    expect(mocks.decide).toHaveBeenCalledWith({ id: 'grapes', decision: 'APPROVE', catalogId: null })
  })

  it('asks for a catalog entry before approving an unmatched country and sends the chosen one', async () => {
    const { result } = render()
    await act(() => result.current.approve(unmatched))
    expect(mocks.decide).not.toHaveBeenCalled()
    expect(result.current.choice).toMatchObject({ kind: 'COUNTRY', catalogId: '' })
    expect(result.current.choiceOptions.map((option) => option.id)).toEqual(['ar', 'cl'])

    await act(() => result.current.confirmChoice())
    expect(mocks.decide).not.toHaveBeenCalled()
    expect(result.current.choice?.error).toBe('admin.catalogSuggestions.choice.required')

    act(() => result.current.setChoiceCatalogId('ar'))
    expect(result.current.choice?.error).toBeNull()
    await act(() => result.current.confirmChoice())
    expect(mocks.decide).toHaveBeenCalledWith({ id: 'country-unmatched', decision: 'APPROVE', catalogId: 'ar' })
    expect(result.current.choice).toBeNull()
    expect(result.current.suggestions.map((item) => item.id)).not.toContain('country-unmatched')
  })

  it('offers every region, or the regions of the chosen country', async () => {
    const { result } = render()
    await act(() => result.current.approve(regionUnmatched))
    expect(result.current.choice?.kind).toBe('REGION')
    expect(result.current.choiceOptions.map((option) => option.id)).toEqual(['uco', 'maipo'])
    act(() => result.current.setChoiceCatalogId('maipo'))
    act(() => result.current.setChoiceCountryId('ar'))
    expect(result.current.choiceOptions.map((option) => option.id)).toEqual(['uco'])
    expect(result.current.choice?.catalogId).toBe('')
    act(() => result.current.cancelChoice())
    expect(result.current.choice).toBeNull()
  })

  it('rejects a suggestion and removes its row', async () => {
    const { result } = render()
    await act(() => result.current.reject(unmatched))
    expect(mocks.decide).toHaveBeenCalledWith({ id: 'country-unmatched', decision: 'REJECT', catalogId: null })
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'success', message: 'admin.catalogSuggestions.rejected' })
    expect(result.current.suggestions.map((item) => item.id)).not.toContain('country-unmatched')
  })

  it('tells the reviewer the wine already has the data and keeps the row so it can be rejected', async () => {
    mocks.decide.mockRejectedValueOnce(refused('CATALOG_SUGGESTION_OUTDATED'))
    const { result } = render()
    await act(() => result.current.approve(matched))
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'admin.catalogSuggestions.errors.CATALOG_SUGGESTION_OUTDATED' })
    expect(result.current.isOutdated('region-matched')).toBe(true)
    expect(result.current.suggestions.map((item) => item.id)).toContain('region-matched')
  })

  it('opens the catalog picker when the backend cannot resolve the proposed entry', async () => {
    mocks.decide.mockRejectedValueOnce(refused('CATALOG_SUGGESTION_UNRESOLVED'))
    const { result } = render()
    await act(() => result.current.approve(matched))
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'admin.catalogSuggestions.errors.CATALOG_SUGGESTION_UNRESOLVED' })
    expect(result.current.choice).toMatchObject({ kind: 'REGION', catalogId: '' })
    expect(result.current.choice?.suggestion.id).toBe('region-matched')
  })

  it('marks the picker when the chosen entry is refused', async () => {
    const { result } = render()
    await act(() => result.current.approve(unmatched))
    act(() => result.current.setChoiceCatalogId('cl'))
    mocks.decide.mockRejectedValueOnce(refused('INVALID_CATALOG_SUGGESTION_CHOICE'))
    await act(() => result.current.confirmChoice())
    expect(result.current.choice?.error).toBe('admin.catalogSuggestions.errors.INVALID_CATALOG_SUGGESTION_CHOICE')
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'admin.catalogSuggestions.errors.INVALID_CATALOG_SUGGESTION_CHOICE' })
  })

  it.each([
    [refused('CATALOG_SUGGESTION_ALREADY_REVIEWED'), 'CATALOG_SUGGESTION_ALREADY_REVIEWED'],
    [refused('NOT_FOUND'), 'NOT_FOUND'],
  ])('drops a suggestion that is no longer pending (%s)', async (error, key) => {
    mocks.decide.mockRejectedValueOnce(error)
    const { result } = render()
    await act(() => result.current.reject(matched))
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: `admin.catalogSuggestions.errors.${key}` })
    expect(result.current.suggestions.map((item) => item.id)).not.toContain('region-matched')
  })

  it('keeps the row and says the decision was not saved on any other failure', async () => {
    mocks.decide.mockRejectedValueOnce(new Error('offline'))
    const { result } = render()
    await act(() => result.current.reject(matched))
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'admin.catalogSuggestions.errors.generic' })
    expect(result.current.suggestions.map((item) => item.id)).toContain('region-matched')
    expect(result.current.isOutdated('region-matched')).toBe(false)
  })
})
