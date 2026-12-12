import { act, renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useRegistrationPayment } from './useRegistrationPayment'

const mocks = vi.hoisted(() => ({ start: vi.fn(), toast: vi.fn(), enabled: true }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
vi.mock('@/presentation/hooks/useEventCheckout', () => ({ useEventCheckout: () => ({ start: mocks.start, pending: false }) }))
vi.mock('@/shared/config/featureFlags', () => ({ isEventPaymentsEnabled: () => mocks.enabled }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))

beforeEach(() => {
  vi.clearAllMocks()
  mocks.enabled = true
})

describe('useRegistrationPayment', () => {
  it('opens the checkout of the registration without a message when the provider answers with a link', async () => {
    mocks.start.mockResolvedValue(true)
    const { result } = renderHook(() => useRegistrationPayment())
    await act(() => result.current.pay('event', 'registration'))
    expect(mocks.start).toHaveBeenCalledWith('event', 'registration')
    expect(mocks.toast).not.toHaveBeenCalled()
    expect(result.current).toMatchObject({ enabled: true, pending: false })
  })

  it('says the checkout is still being prepared when no link came back', async () => {
    mocks.start.mockResolvedValue(false)
    const { result } = renderHook(() => useRegistrationPayment())
    await act(() => result.current.pay('event', 'registration'))
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'info', message: 'eventBooking.checkoutPending' })
  })

  it('explains a refused checkout with the booking error copy', async () => {
    mocks.start.mockRejectedValue({ status: 409, code: 'UNKNOWN_CODE' })
    const { result } = renderHook(() => useRegistrationPayment())
    await act(() => result.current.pay('event', 'registration'))
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'eventBooking.checkoutError' })
  })

  it('reports payments switched off', () => {
    mocks.enabled = false
    expect(renderHook(() => useRegistrationPayment()).result.current.enabled).toBe(false)
  })
})
