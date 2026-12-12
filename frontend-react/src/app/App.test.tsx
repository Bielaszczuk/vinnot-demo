import { render, screen } from '@testing-library/react'
import { expect, it, vi } from 'vitest'
import { App } from './App'

vi.mock('@services/auth.service', () => ({
  authService: { getCurrentUser: vi.fn().mockRejectedValue(new Error('no session')), restoreSession: vi.fn().mockResolvedValue(null), logout: vi.fn() },
  AuthApiError: class AuthApiError extends Error {
    statusCode = 500
    isSessionExpired = false
  },
}))
// A page outside the AppShell that crashes while rendering.
vi.mock('@pages/events/PaymentReturnPage', () => ({
  PaymentReturnPage: () => { throw new Error('SECRET render failure') },
}))

it('recovers a crash outside the AppShell with the illustrated error instead of a blank page', async () => {
  const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
  window.history.pushState({}, '', '/payments/return?receipt=abc')
  try {
    render(<App />)
    expect(await screen.findByRole('heading', { name: 'Algo no salió como esperábamos' })).toBeInTheDocument()
    expect(screen.queryByText(/SECRET/)).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /reintentar/i })).toBeInTheDocument()
  } finally {
    window.history.pushState({}, '', '/')
    consoleError.mockRestore()
  }
})
