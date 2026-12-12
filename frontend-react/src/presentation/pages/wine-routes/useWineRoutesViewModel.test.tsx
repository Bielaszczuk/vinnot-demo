import { act, fireEvent, render, renderHook, screen } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useWineRoutesViewModel } from './useWineRoutesViewModel'
import { useWineRoutes } from '@hooks/queries/wineRoute/useWineRoutes'

const lang = vi.hoisted(() => ({ value: 'es-AR' }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: lang.value } }) }))
vi.mock('@hooks/useDebounce', () => ({ useDebounce: (value: string) => value }))
const motion = vi.hoisted(() => ({ reduced: false }))
vi.mock('@hooks/useReducedMotion', () => ({ useReducedMotion: () => motion.reduced }))
vi.mock('@hooks/queries/wineRoute/useWineRoutes', () => ({ useWineRoutes: vi.fn() }))
vi.mock('@hooks/queries/wine/useCountries', () => ({ useCountries: () => ({ data: [
  { id: 'ar', name: 'Argentina' }, { id: 'br', name: 'Brasil' }, { id: 'de', name: 'Alemania' }, { id: 'bt', name: 'Bután' }, { id: 'be', name: 'Bélgica' },
] }) }))
vi.mock('@hooks/queries/wine/useRegions', () => ({ useRegions: () => ({ data: [{ id: 'mza', name: 'Mendoza', countryId: 'ar' }, { id: 'av', name: 'Ávila', countryId: 'ar' }] }) }))

const serverPage = {
  routes: [{ id: 'r1', name: 'Uco', difficulty: 'short' }],
  pagination: { totalItems: 41, totalPages: 3, pageNumber: 1 },
}

beforeEach(() => {
  lang.value = 'es-AR'
  window.scrollTo = vi.fn() as never
  vi.mocked(useWineRoutes).mockReturnValue({
    data: serverPage, isLoading: false, isError: false, error: null, refetch: vi.fn(),
  } as unknown as ReturnType<typeof useWineRoutes>)
})

function setup(initial = '/wine-routes') {
  const wrapper = ({ children }: { children: ReactNode }) => <MemoryRouter initialEntries={[initial]}>{children}</MemoryRouter>
  return renderHook(() => ({ vm: useWineRoutesViewModel(), location: useLocation() }), { wrapper })
}

it('asks the API for search, country, region and difficulty instead of filtering the page in the browser', () => {
  const { result } = setup('/wine-routes?search=uco&difficulty=long&country=Argentina&region=Mendoza&page=1')
  expect(useWineRoutes).toHaveBeenLastCalledWith(
    { search: 'uco', difficulty: 'long', country: 'Argentina', region: 'Mendoza' }, 1, 20,
  )
  // The server already filtered: the page is shown as returned, so count and pages match the list.
  expect(result.current.vm.routes).toEqual(serverPage.routes)
  expect(result.current.vm.totalItems).toBe(41)
  expect(result.current.vm.totalPages).toBe(3)
})

it('requests the plain list without filters', () => {
  setup()
  expect(useWineRoutes).toHaveBeenLastCalledWith(undefined, 0, 20)
})

it('keeps filters and page in the URL so they survive Back', () => {
  vi.useFakeTimers()
  const { result } = setup('/wine-routes?page=2')
  act(() => result.current.vm.handleCountryChange('Argentina'))
  act(() => result.current.vm.handleRegionChange('Mendoza'))
  act(() => result.current.vm.handleDifficultyChange('medium'))
  act(() => result.current.vm.handleSearchChange('valle'))
  act(() => { vi.advanceTimersByTime(350) })
  vi.useRealTimers()
  act(() => result.current.vm.goToPage(1))
  expect(new URLSearchParams(result.current.location.search).toString())
    .toBe('country=Argentina&region=Mendoza&difficulty=medium&search=valle&page=1')
  expect(result.current.vm.regionOptions).toEqual([{ value: 'Ávila', label: 'Ávila' }, { value: 'Mendoza', label: 'Mendoza' }])
  act(() => result.current.vm.handleCountryChange('Chile'))
  expect(result.current.location.search).toBe('?country=Chile&difficulty=medium&search=valle')
  act(() => result.current.vm.clearFilters())
  expect(result.current.location.search).toBe('')
  expect(result.current.vm.hasActiveFilters).toBe(false)
})

it('ignores an unknown difficulty in the URL', () => {
  const { result } = setup('/wine-routes?difficulty=extreme')
  expect(result.current.vm.selectedDifficulty).toBeNull()
  expect(useWineRoutes).toHaveBeenLastCalledWith(undefined, 0, 20)
})

describe('page change scroll', () => {
  beforeEach(() => { motion.reduced = false })

  it('scrolls smoothly to the top when motion is allowed', () => {
    const { result } = setup()
    act(() => result.current.vm.goToPage(1))
    expect(window.scrollTo).toHaveBeenCalledWith({ top: 0, behavior: 'smooth' })
  })

  it('jumps to the top without smooth scrolling under reduced motion', () => {
    motion.reduced = true
    const { result } = setup()
    act(() => result.current.vm.goToPage(1))
    expect(window.scrollTo).toHaveBeenCalledWith({ top: 0, behavior: 'auto' })
  })
})

it('labels countries in the interface language and orders them by that label, while the value stays the stored name', () => {
  lang.value = 'en-US'
  expect(setup().result.current.vm.countryOptions).toEqual([
    { value: 'Argentina', label: 'Argentina' }, { value: 'Bélgica', label: 'Belgium' }, { value: 'Bután', label: 'Bhutan' },
    { value: 'Brasil', label: 'Brazil' }, { value: 'Alemania', label: 'Germany' },
  ])
  lang.value = 'es-AR'
  expect(setup().result.current.vm.countryOptions.map((option) => option.label)).toEqual(['Alemania', 'Argentina', 'Bélgica', 'Brasil', 'Bután'])
})

describe('typing in the search box', () => {
  function SearchBox() {
    const { vm, location } = { vm: useWineRoutesViewModel(), location: useLocation() }
    return (
      <>
        <input aria-label="search" value={vm.search} onChange={(event) => vm.handleSearchChange(event.target.value)} />
        <output>{location.search}</output>
      </>
    )
  }

  function renderBox() {
    render(<MemoryRouter initialEntries={['/wine-routes']}><SearchBox /></MemoryRouter>)
    return screen.getByLabelText('search') as HTMLInputElement
  }

  afterEach(() => { vi.useRealTimers() })

  it('keeps every character typed before the router applies the URL', () => {
    vi.useFakeTimers()
    const box = renderBox()
    // Keystrokes arrive faster than the router renders its transition.
    act(() => {
      for (const key of 'uco') fireEvent.change(box, { target: { value: box.value + key } })
    })
    expect(box.value).toBe('uco')
    act(() => { vi.advanceTimersByTime(350) })
    expect(box.value).toBe('uco')
    expect(screen.getByRole('status').textContent).toBe('?search=uco')
    expect(useWineRoutes).toHaveBeenLastCalledWith({ search: 'uco', difficulty: undefined, country: undefined, region: undefined }, 0, 20)
  })
})
