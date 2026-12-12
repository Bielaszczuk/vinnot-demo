import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { PaymentAccountPage } from './PaymentAccountPage'
import { illustrations } from '@shared/illustrations'

const vm = vi.hoisted(() => ({ current: {} as Record<string, unknown> }))
vi.mock('@hooks/usePaymentAccountConnection', () => ({ usePaymentAccountConnection: () => vm.current }))

function show(state: Record<string, unknown>) {
  vm.current = { t: (key: string) => key, callbackPage: false, isInitializing: false, status: 'idle', message: null, ...state }
  render(
    <MemoryRouter initialEntries={['/partner/payments']}>
      <Routes>
        <Route path="/partner/payments" element={<PaymentAccountPage />} />
        <Route path="/403" element={<p>forbidden page</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

beforeEach(() => { vm.current = {} })

it('sends a signed-in account without the partner role to the forbidden page instead of looping through sign-in', () => {
  show({ signedIn: true, allowed: false })
  expect(screen.getByText('forbidden page')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'auth.login' })).toBeNull()
})

it('still asks an anonymous visitor to sign in and come back', () => {
  show({ signedIn: false, allowed: false })
  expect(screen.getByText('payments.signInRequired')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'auth.login' })).toHaveAttribute('href', '/login?returnUrl=%2Fpartner%2Fpayments')
})

const art = () => document.querySelector('main img')

it.each([
  ['loading', illustrations.timeout],
  ['success', illustrations.paymentConfirmed],
  ['error', illustrations.paymentNotCompleted],
])('shows the %s Mercado Pago return with its illustration', (status, src) => {
  show({ callbackPage: true, status })
  expect(art()).toHaveAttribute('src', src)
  expect(art()).toHaveAttribute('alt', '')
})

it.each([
  [{ connected: true, status: 'idle' }, illustrations.paymentConfirmed],
  [{ connected: false, status: 'idle' }, illustrations.partnerEvents],
  [{ connected: false, status: 'error' }, illustrations.paymentNotCompleted],
])('shows the connection state %o with its illustration', (state, src) => {
  show({ signedIn: true, allowed: true, ...state })
  expect(art()).toHaveAttribute('src', src)
})

it('keeps the way back to the app on an illustrated return', () => {
  const openApp = vi.fn()
  show({ callbackPage: true, status: 'error', returnToApp: true, openApp })
  expect(art()).toHaveAttribute('src', illustrations.paymentNotCompleted)
  screen.getByRole('button', { name: 'payments.returnToApp' }).click()
  expect(openApp).toHaveBeenCalledTimes(1)
})

it('shows no illustration while asking an anonymous visitor to sign in', () => {
  show({ signedIn: false, allowed: false })
  expect(art()).toBeNull()
})
