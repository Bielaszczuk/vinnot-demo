import { act, renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useEventDetailsViewModel } from './useEventDetailsViewModel'

/** Shape of a transport failure as the API layer rejects it. */
const apiError = (status: number, code: string, message: string) => Object.assign(new Error(message), { status, code })

const ID = '0b6f6c1e-2f43-4f7a-9d0e-4c1b2a3d4e5f'
const mocks = vi.hoisted(() => ({
  toast: vi.fn(), confirm: vi.fn(), cancel: vi.fn(), share: vi.fn(),
  event: { current: null as Record<string, unknown> | null },
  registration: { current: null as Record<string, unknown> | null },
  query: { current: {} as Record<string, unknown> },
  confirmAttendance: vi.fn(), refetchEvent: vi.fn(), refetchRegistration: vi.fn(), register: vi.fn(), openLink: vi.fn(),
  registrationQuery: vi.fn(),
}))
vi.mock('react-router-dom', () => ({ useParams: () => ({ id: ID }), useNavigate: () => vi.fn(), useLocation: () => ({ key: 'previous' }) }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: 'es-AR' } }) }))
vi.mock('@hooks/queries/event/useEvent', () => ({
  useEvent: () => ({ data: mocks.event.current, isLoading: false, isError: false, error: null, refetch: mocks.refetchEvent, ...mocks.query.current }),
}))
vi.mock('@hooks/queries/event/useRegisterForEvent', () => ({ useRegisterForEvent: () => ({ mutateAsync: mocks.register, isPending: false }) }))
vi.mock('@services/externalLinks.service', () => ({ externalLinksService: { openInNewTab: mocks.openLink } }))
vi.mock('@hooks/queries/event/useEventRegistration', () => ({
  useMyEventRegistration: (eventId: string | undefined, enabled: boolean) => {
    mocks.registrationQuery(eventId, enabled)
    return { data: mocks.registration.current, refetch: mocks.refetchRegistration }
  },
  useConfirmEventAttendance: () => ({ mutateAsync: mocks.confirmAttendance, isPending: false }),
}))
vi.mock('@hooks/queries/event/useCancelRegistration', () => ({ useCancelRegistration: () => ({ mutateAsync: mocks.cancel, isPending: false }) }))
vi.mock('@/presentation/hooks/useEventCheckout', () => ({ useEventCheckout: () => ({ start: vi.fn(), pending: false }) }))
vi.mock('@/shared/config/featureFlags', () => ({ isEventPaymentsEnabled: () => false }))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ isAuthenticated: true, user: { id: 'u1' } }) }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))
vi.mock('@hooks/useConfirm', () => ({ useConfirm: () => ({ confirm: mocks.confirm }) }))
vi.mock('@hooks/useShareLink', () => ({ useShareLink: () => mocks.share }))
vi.mock('@hooks/useCurrentTime', () => ({ useCurrentTime: () => new Date('2026-10-01T00:00:00Z') }))

const event = (status: string) => ({
  id: ID, title: 'Harvest', status, startDate: new Date('2026-11-20T18:00:00Z'), endDate: new Date('2026-11-20T21:00:00Z'),
  maxAttendees: 10, currentAttendees: 2, location: {}, organizer: { id: 'org' },
})

beforeEach(() => {
  vi.resetAllMocks()
  mocks.event.current = event('PUBLISHED')
  mocks.registration.current = { id: 'reg', status: 'CONFIRMED' }
  mocks.query.current = {}
})

describe('own registration request', () => {
  it('asks for the registration only once the event exists', () => {
    renderHook(() => useEventDetailsViewModel())
    expect(mocks.registrationQuery).toHaveBeenLastCalledWith(ID, true)
  })

  it('does not ask for the registration of an event that could not be found', () => {
    mocks.event.current = null
    mocks.query.current = { isError: true, error: { status: 404 } }
    renderHook(() => useEventDetailsViewModel())
    expect(mocks.registrationQuery).toHaveBeenLastCalledWith(ID, false)
  })
})

describe('cancelling one\'s own registration', () => {
  it('asks first, then cancels and confirms it', async () => {
    mocks.confirm.mockResolvedValue(true)
    mocks.cancel.mockResolvedValue(undefined)
    const { result } = renderHook(useEventDetailsViewModel)

    await act(() => result.current.cancelRegistration())

    expect(mocks.confirm).toHaveBeenCalledWith(expect.objectContaining({
      title: 'events.registration.cancelRegistration',
      message: 'events.registration.cancelPrompt',
      confirmLabel: 'events.registration.cancelRegistration',
      variant: 'danger',
    }))
    expect(mocks.cancel).toHaveBeenCalledWith(ID)
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'success', message: 'events.registration.cancelled' })
  })

  it('keeps the registration when the person changes their mind', async () => {
    mocks.confirm.mockResolvedValue(false)
    const { result } = renderHook(useEventDetailsViewModel)
    await act(() => result.current.cancelRegistration())
    expect(mocks.cancel).not.toHaveBeenCalled()
  })

  it('reports a failed cancellation', async () => {
    mocks.confirm.mockResolvedValue(true)
    mocks.cancel.mockRejectedValue(apiError(500, 'INTERNAL', 'boom'))
    const { result } = renderHook(useEventDetailsViewModel)
    await act(() => result.current.cancelRegistration())
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'events.registration.cancelError' })
  })
})

describe('sharing an event', () => {
  it('is offered once the event has a public page', () => {
    for (const status of ['PUBLISHED', 'SOLD_OUT', 'COMPLETED', 'CANCELLED']) {
      mocks.event.current = event(status)
      expect(renderHook(useEventDetailsViewModel).result.current.canShare).toBe(true)
    }
  })

  it('is hidden while the event is a draft', () => {
    mocks.event.current = event('DRAFT')
    expect(renderHook(useEventDetailsViewModel).result.current.canShare).toBe(false)
  })

  it('is hidden for an event cancelled straight from draft', () => {
    mocks.event.current = { ...event('CANCELLED'), publiclyVisible: false }
    expect(renderHook(useEventDetailsViewModel).result.current.canShare).toBe(false)
  })
})

describe('confirming attendance', () => {
  it('explains an expired hold or a registration changed elsewhere and reloads both', async () => {
    mocks.registration.current = { id: 'reg', status: 'AWAITING_ATTENDEE_CONFIRMATION' }
    const { result } = renderHook(useEventDetailsViewModel)
    mocks.confirmAttendance.mockRejectedValueOnce(apiError(400, 'REGISTRATION_HOLD_EXPIRED', 'expired'))
    await act(() => result.current.confirmAttendance())
    expect(mocks.toast).toHaveBeenLastCalledWith({ type: 'error', message: 'events.registration.holdExpired' })
    mocks.confirmAttendance.mockRejectedValueOnce(apiError(400, 'INVALID_REGISTRATION_TRANSITION', 'cancelled'))
    await act(() => result.current.confirmAttendance())
    expect(mocks.toast).toHaveBeenLastCalledWith({ type: 'error', message: 'events.registration.noLongerPending' })
    expect(mocks.refetchRegistration).toHaveBeenCalledTimes(2)
    expect(mocks.refetchEvent).toHaveBeenCalledTimes(2)
  })

  it('keeps the generic message for other failures without reloading', async () => {
    mocks.registration.current = { id: 'reg', status: 'AWAITING_ATTENDEE_CONFIRMATION' }
    mocks.confirmAttendance.mockRejectedValueOnce(apiError(0, 'NETWORK_ERROR', 'offline'))
    const { result } = renderHook(useEventDetailsViewModel)
    await act(() => result.current.confirmAttendance())
    expect(mocks.toast).toHaveBeenLastCalledWith({ type: 'error', message: 'events.attendanceConfirmError' })
    expect(mocks.refetchRegistration).not.toHaveBeenCalled()
  })
})

describe('event capacity and missing events', () => {
  it('counts held places, so an event full of holds is sold out', () => {
    mocks.event.current = { ...event('PUBLISHED'), maxAttendees: 2, currentAttendees: 0, heldAttendees: 2, availableSpots: 0 }
    expect(renderHook(useEventDetailsViewModel).result.current).toMatchObject({ isSoldOut: true, capacityPercent: 100, heldSpots: 2 })
  })

  it('treats a 404 as not found, not as a failure to retry', () => {
    mocks.event.current = null
    mocks.query.current = { isError: true, error: apiError(404, 'EVENT_NOT_FOUND', 'missing') }
    expect(renderHook(useEventDetailsViewModel).result.current).toMatchObject({ notFound: true, isError: false })
    mocks.query.current = { isError: true, error: apiError(500, 'INTERNAL', 'boom') }
    expect(renderHook(useEventDetailsViewModel).result.current).toMatchObject({ notFound: false, isError: true })
  })
})

describe('external links', () => {
  it('opens the event place in Maps in a new tab, by coordinates or by address', () => {
    mocks.event.current = { ...event('PUBLISHED'), location: { latitude: -32.9, longitude: -68.8, address: 'San Martín 1', city: 'Mendoza' } }
    renderHook(useEventDetailsViewModel).result.current.openInMaps()
    expect(mocks.openLink).toHaveBeenLastCalledWith('https://maps.google.com/?q=-32.9,-68.8')
    mocks.event.current = { ...event('PUBLISHED'), location: { latitude: null, longitude: null, address: 'San Martín 1', city: 'Mendoza' } }
    renderHook(useEventDetailsViewModel).result.current.openInMaps()
    expect(mocks.openLink).toHaveBeenLastCalledWith('https://maps.google.com/?q=San%20Mart%C3%ADn%201%20Mendoza')
  })

  it('opens no window after the registration request; the contact action stays in the sidebar', async () => {
    mocks.event.current = { ...event('PUBLISHED'), price: 0 }
    mocks.register.mockResolvedValue({ id: 'reg', status: 'PENDING', contactActionUrl: 'https://wa.me/5491100000000' })
    const windowOpen = vi.spyOn(window, 'open').mockImplementation(() => null)
    const { result } = renderHook(useEventDetailsViewModel)
    await act(() => result.current.submitRegistration({ attendeeCount: 1 } as never))
    expect(mocks.register).toHaveBeenCalledOnce()
    expect(mocks.openLink).not.toHaveBeenCalled()
    expect(windowOpen).not.toHaveBeenCalled()
    windowOpen.mockRestore()
  })
})
