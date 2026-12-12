import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { createInstance } from 'i18next'
import { initReactI18next } from 'react-i18next'
import { beforeAll, expect, it, vi } from 'vitest'
import en from '@i18n/locales/en-US.json'
import { WineSearchPage } from './WineSearchPage'

const i18n = createInstance()
const vm = vi.hoisted(() => ({ catalogTotal: null as { value: number; exact: boolean } | null }))
vi.mock('@components/features/wine/WineResultsGrid', () => ({ WineResultsGrid: () => null }))
vi.mock('./useWineSearchViewModel', () => ({
  useWineSearchViewModel: () => ({
    t: i18n.t, locationStatus: 'global', search: '', searchMaxLength: 512, searchAtLimit: false, selectedType: '',
    selectedGrape: '', selectedCountry: '', selectedCountryLabel: '', selectedRegion: '', page: 0, wines: [],
    isLoading: false, isError: false, retry: vi.fn(), error: null, catalogTotal: vm.catalogTotal, totalPages: 1,
    hasActiveFilters: false, grapeOptions: [], countryOptions: [], regionOptions: [], typeOptions: [],
    handleSearchChange: vi.fn(), handleTypeChange: vi.fn(), handleGrapeChange: vi.fn(), handleCountryChange: vi.fn(),
    handleRegionChange: vi.fn(), handlePageChange: vi.fn(), clearFilters: vi.fn(),
  }),
}))

beforeAll(async () => {
  await i18n.use(initReactI18next).init({ lng: 'en-US', resources: { 'en-US': { translation: en } } })
})

function mount(total: { value: number; exact: boolean } | null) {
  vm.catalogTotal = total
  return render(<MemoryRouter><WineSearchPage /></MemoryRouter>)
}

it('shows an exact total as a plain count', () => {
  mount({ value: 41, exact: true })
  expect(screen.getByText('41 wines available')).toBeInTheDocument()
})

it('shows a total the server only knows as a lower bound as "more than"', () => {
  mount({ value: 500, exact: false })
  expect(screen.getByText('More than 500 wines available')).toBeInTheDocument()
})

it('shows no count instead of zero while the total is unknown', () => {
  mount(null)
  expect(screen.queryByText(/wines available/)).toBeNull()
})
