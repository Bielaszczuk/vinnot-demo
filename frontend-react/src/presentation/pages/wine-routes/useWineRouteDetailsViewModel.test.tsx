import { renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { WineRoute } from '@domain/route/route.types'
import { useWineRouteDetailsViewModel } from './useWineRouteDetailsViewModel'

const route = vi.hoisted(() => ({ current: null as Partial<WineRoute> | null }))
vi.mock('react-router-dom', () => ({ useParams: () => ({ id: 'r1' }), useNavigate: () => vi.fn(), useLocation: () => ({ key: 'previous' }) }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
vi.mock('@hooks/queries/wineRoute/useWineRoute', () => ({
  useWineRoute: () => ({ data: route.current, isLoading: false, isError: false, error: null, refetch: vi.fn() }),
}))
vi.mock('@hooks/useShareLink', () => ({ useShareLink: () => vi.fn() }))
const links = vi.hoisted(() => ({ open: vi.fn() }))
vi.mock('@services/externalLinks.service', () => ({ externalLinksService: { openInNewTab: links.open } }))

const base = { id: 'r1', name: 'Ruta', stops: [], duration: 0, days: null, difficulty: null, isPublished: true } as Partial<WineRoute>
const stop = (duration: number) => ({ id: `s${duration}`, name: 'Stop', duration, location: { latitude: null, longitude: null } })

beforeEach(() => { route.current = { ...base } })

describe('route duration', () => {
  it('uses the route minutes as they come, without multiplying them', () => {
    route.current = { ...base, duration: 240 }
    expect(renderHook(useWineRouteDetailsViewModel).result.current.totalDurationMinutes).toBe(240)
  })

  it('still adds up the stop durations when the stops have them', () => {
    route.current = { ...base, duration: 240, stops: [stop(60), stop(90)] as WineRoute['stops'] }
    expect(renderHook(useWineRouteDetailsViewModel).result.current.totalDurationMinutes).toBe(150)
  })
})

describe('route sharing', () => {
  it('is offered for a published route only', () => {
    expect(renderHook(useWineRouteDetailsViewModel).result.current.canShare).toBe(true)
    route.current = { ...base, isPublished: false }
    expect(renderHook(useWineRouteDetailsViewModel).result.current.canShare).toBe(false)
  })
})

describe('route distance', () => {
  it('stays unknown when the route has none, so no "0 m" is shown', () => {
    route.current = { ...base, distance: null }
    expect(renderHook(useWineRouteDetailsViewModel).result.current.totalDistanceKm).toBeNull()
    route.current = { ...base, distance: 12 }
    expect(renderHook(useWineRouteDetailsViewModel).result.current.totalDistanceKm).toBe(12)
  })
})

describe('route directions', () => {
  beforeEach(() => links.open.mockClear())

  it('opens Maps directions through every stop in order, in a new tab', () => {
    route.current = { ...base, stops: [
      { id: 'a', name: 'Uno', duration: 0, location: { latitude: -33, longitude: -68 } },
      { id: 'b', name: 'Dos', duration: 0, location: { latitude: null, longitude: null } },
    ] as WineRoute['stops'] }
    renderHook(useWineRouteDetailsViewModel).result.current.startNavigation()
    expect(links.open).toHaveBeenCalledWith('https://www.google.com/maps/dir/?api=1&origin=-33,-68&destination=Dos&travelmode=driving')
  })

  it('opens nothing for a route without stops', () => {
    renderHook(useWineRouteDetailsViewModel).result.current.startNavigation()
    expect(links.open).not.toHaveBeenCalled()
  })
})
