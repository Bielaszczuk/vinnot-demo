import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { CatalogSuggestion } from '@domain/admin/catalogSuggestion'
import { AdminCatalogSuggestionsPage } from './AdminCatalogSuggestionsPage'

const viewModel = vi.hoisted(() => vi.fn())
vi.mock('./useAdminCatalogSuggestionsViewModel', () => ({ useAdminCatalogSuggestionsViewModel: viewModel }))
vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: (key: string, options?: Record<string, unknown>) => (options ? `${key}:${JSON.stringify(options)}` : key),
    i18n: { language: 'es-AR', resolvedLanguage: 'es-AR' },
  }),
}))
afterEach(cleanup)

const matched: CatalogSuggestion = {
  id: 'region-matched', wineId: 'w-1', wineName: 'Gran Reserva', wineryName: 'Famiglia Furfaro', field: 'REGION',
  proposedValue: 'Valle de Uco', proposedValues: ['Valle de Uco'], confidence: 'HIGH',
  catalogMatch: { id: 'uco', name: 'Valle de Uco (Mendoza)' }, createdAt: '2026-11-17T10:00:00Z',
  proposedComposition: null, proposedAltitude: null,
  sources: [{ url: 'https://www.bodega.com/gran-reserva', title: null }],
}
const unmatched: CatalogSuggestion = {
  ...matched, id: 'country-unmatched', wineId: 'w-2', wineName: 'Blend', wineryName: null, field: 'COUNTRY',
  proposedValue: 'Argentine Republic', proposedValues: ['Argentine Republic'], confidence: 'MEDIUM', catalogMatch: null,
}
const grapes: CatalogSuggestion = {
  ...matched, id: 'grapes', wineId: 'w-3', wineName: 'Corte', field: 'GRAPES', proposedValue: 'Malbec',
  proposedValues: ['Malbec', 'Cabernet Franc'], catalogMatch: null,
}

const blend: CatalogSuggestion = {
  ...matched, id: 'blend', wineId: 'w-4', wineName: 'Piedra Parada Red Blend', wineryName: 'Patagonian Wines', field: 'GRAPES',
  proposedValue: 'Merlot', proposedValues: ['Merlot', 'Pinot Noir'], catalogMatch: null,
  proposedComposition: [{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: 30 }],
  sources: [
    { url: 'https://www.patagonianwines.com/red-blend', title: 'Red Blend — Patagonian Wines' },
    { url: 'https://www.vinosdelsur.com.ar/piedra-parada', title: null },
  ],
}
const altitude: CatalogSuggestion = {
  ...matched, id: 'altitude', wineId: 'w-5', wineName: 'Altura Malbec', field: 'ALTITUDE', proposedValue: '1100-1300',
  proposedValues: [], catalogMatch: null, proposedAltitude: { minMeters: 1100, maxMeters: 1300 },
}

const actions = {
  approve: vi.fn(), reject: vi.fn(), setPage: vi.fn(), refetch: vi.fn(),
  setChoiceCountryId: vi.fn(), setChoiceCatalogId: vi.fn(), confirmChoice: vi.fn(), cancelChoice: vi.fn(),
}

function renderPage(overrides: Record<string, unknown> = {}) {
  viewModel.mockReturnValue({
    t: (key: string, options?: Record<string, unknown>) => (options ? `${key}:${JSON.stringify(options)}` : key),
    suggestions: [matched, unmatched, grapes], page: 0, totalPages: 1, totalItems: 3,
    isLoading: false, isError: false, isDeciding: false, pendingId: null,
    isOutdated: () => false, choice: null, choiceOptions: [], countries: [],
    ...actions,
    ...overrides,
  })
  return render(<MemoryRouter><AdminCatalogSuggestionsPage /></MemoryRouter>)
}

describe('catalog suggestions page', () => {
  beforeEach(() => vi.clearAllMocks())

  it('lists each suggestion with its wine, field, proposal, catalog match, confidence and date', () => {
    renderPage()
    const row = screen.getByText('Gran Reserva').closest('tr')!
    expect(within(row).getByRole('link', { name: 'Gran Reserva' })).toHaveAttribute('href', '/wines/w-1')
    expect(within(row).getByText('Famiglia Furfaro')).toBeInTheDocument()
    expect(within(row).getByText('admin.catalogSuggestions.fields.REGION')).toBeInTheDocument()
    expect(within(row).getByText('Valle de Uco')).toBeInTheDocument()
    expect(within(row).getByText(/admin\.catalogSuggestions\.matched:.*Valle de Uco \(Mendoza\)/)).toBeInTheDocument()
    expect(within(row).getByText('admin.catalogSuggestions.confidence.HIGH')).toBeInTheDocument()

    const unmatchedRow = screen.getByText('Blend').closest('tr')!
    expect(within(unmatchedRow).getByText('admin.catalogSuggestions.unmatched')).toBeInTheDocument()
    expect(within(unmatchedRow).getByText('admin.catalogSuggestions.confidence.MEDIUM')).toBeInTheDocument()

    const grapesRow = screen.getByText('Corte').closest('tr')!
    expect(within(grapesRow).getByText('Malbec, Cabernet Franc')).toBeInTheDocument()
    expect(within(grapesRow).queryByText('admin.catalogSuggestions.unmatched')).toBeNull()
  })

  it('shows the grapes with their percents, the altitude range and every verified source as an external link', () => {
    renderPage({ suggestions: [blend, altitude] })
    const blendRow = screen.getByText('Piedra Parada Red Blend').closest('tr')!
    expect(within(blendRow).getByText('70% Merlot, 30% Pinot Noir')).toBeInTheDocument()
    const titled = within(blendRow).getByRole('link', { name: 'Red Blend — Patagonian Wines' })
    expect(titled).toHaveAttribute('href', 'https://www.patagonianwines.com/red-blend')
    expect(titled).toHaveAttribute('target', '_blank')
    expect(titled).toHaveAttribute('rel', 'noopener noreferrer')
    expect(within(blendRow).getByRole('link', { name: 'vinosdelsur.com.ar' }))
      .toHaveAttribute('href', 'https://www.vinosdelsur.com.ar/piedra-parada')
    expect(within(blendRow).getByText('admin.catalogSuggestions.sources')).toBeInTheDocument()

    const altitudeRow = screen.getByText('Altura Malbec').closest('tr')!
    expect(within(altitudeRow).getByText('admin.catalogSuggestions.fields.ALTITUDE')).toBeInTheDocument()
    expect(within(altitudeRow).getByText('1.100–1.300 m')).toBeInTheDocument()
    expect(within(altitudeRow).queryByText('admin.catalogSuggestions.unmatched')).toBeNull()
    expect(within(altitudeRow).getByRole('link', { name: 'bodega.com' })).toHaveAttribute('href', 'https://www.bodega.com/gran-reserva')
  })

  it('approves an altitude straight from its row', () => {
    renderPage({ suggestions: [altitude] })
    fireEvent.click(screen.getByRole('button', { name: 'admin.catalogSuggestions.approve' }))
    expect(actions.approve).toHaveBeenCalledWith(altitude)
  })

  it('approves and rejects from the row', () => {
    renderPage()
    const row = screen.getByText('Gran Reserva').closest('tr')!
    fireEvent.click(within(row).getByRole('button', { name: 'admin.catalogSuggestions.approve' }))
    fireEvent.click(within(row).getByRole('button', { name: 'admin.catalogSuggestions.reject' }))
    expect(actions.approve).toHaveBeenCalledWith(matched)
    expect(actions.reject).toHaveBeenCalledWith(matched)
  })

  it('explains an outdated suggestion and only lets it be rejected', () => {
    renderPage({ isOutdated: (id: string) => id === 'region-matched' })
    const row = screen.getByText('Gran Reserva').closest('tr')!
    expect(within(row).getByText('admin.catalogSuggestions.outdatedNotice')).toBeInTheDocument()
    expect(within(row).queryByRole('button', { name: 'admin.catalogSuggestions.approve' })).toBeNull()
    expect(within(row).getByRole('button', { name: 'admin.catalogSuggestions.reject' })).toBeEnabled()
  })

  it('asks for a region from the catalog, filtered by country, before approving', () => {
    renderPage({
      choice: { suggestion: { ...matched, catalogMatch: null }, kind: 'REGION', countryId: '', catalogId: '', error: 'admin.catalogSuggestions.choice.required' },
      countries: [{ id: 'ar', code: 'AR', name: 'Argentina' }],
      choiceOptions: [{ id: 'uco', name: 'Valle de Uco' }],
    })
    const dialog = screen.getByRole('dialog')
    expect(within(dialog).getByText(/admin\.catalogSuggestions\.choice\.description:.*Valle de Uco/)).toBeInTheDocument()
    fireEvent.change(within(dialog).getByLabelText('admin.catalogSuggestions.choice.country'), { target: { value: 'ar' } })
    fireEvent.change(within(dialog).getByLabelText('admin.catalogSuggestions.fields.REGION'), { target: { value: 'uco' } })
    expect(within(dialog).getByRole('alert')).toHaveTextContent('admin.catalogSuggestions.choice.required')
    fireEvent.click(within(dialog).getByRole('button', { name: 'admin.catalogSuggestions.approve' }))
    fireEvent.click(within(dialog).getByRole('button', { name: 'common.cancel' }))
    expect(actions.setChoiceCountryId).toHaveBeenCalledWith('ar')
    expect(actions.setChoiceCatalogId).toHaveBeenCalledWith('uco')
    expect(actions.confirmChoice).toHaveBeenCalled()
    expect(actions.cancelChoice).toHaveBeenCalled()
  })

  it('picks a country straight from the country list', () => {
    renderPage({
      choice: { suggestion: unmatched, kind: 'COUNTRY', countryId: '', catalogId: '', error: null },
      countries: [{ id: 'ar', code: 'AR', name: 'Argentina' }],
      choiceOptions: [{ id: 'ar', name: 'Argentina' }],
    })
    const dialog = screen.getByRole('dialog')
    expect(within(dialog).queryByLabelText('admin.catalogSuggestions.choice.country')).toBeNull()
    fireEvent.change(within(dialog).getByLabelText('admin.catalogSuggestions.fields.COUNTRY'), { target: { value: 'ar' } })
    expect(actions.setChoiceCatalogId).toHaveBeenCalledWith('ar')
    expect(within(dialog).queryByRole('alert')).toBeNull()
  })

  it('shows the empty, loading and error states', () => {
    renderPage({ suggestions: [], totalItems: 0 })
    expect(screen.getByText('admin.catalogSuggestions.empty')).toBeInTheDocument()
    cleanup()
    renderPage({ isLoading: true })
    expect(screen.queryByRole('table')).toBeNull()
    expect(screen.getByRole('status')).toBeInTheDocument()
    cleanup()
    renderPage({ isError: true })
    expect(screen.queryByRole('table')).toBeNull()
    fireEvent.click(screen.getByRole('button', { name: /retry/i }))
    expect(actions.refetch).toHaveBeenCalled()
  })

  it('disables the actions of the row being decided', () => {
    renderPage({ isDeciding: true, pendingId: 'region-matched' })
    const row = screen.getByText('Gran Reserva').closest('tr')!
    expect(within(row).getByRole('button', { name: 'admin.catalogSuggestions.reject' })).toBeDisabled()
    const other = screen.getByText('Blend').closest('tr')!
    expect(within(other).getByRole('button', { name: 'admin.catalogSuggestions.reject' })).toBeEnabled()
  })
})
