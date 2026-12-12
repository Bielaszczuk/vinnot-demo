import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { LoginPage } from './LoginPage'
import { illustrations } from '@shared/illustrations'

const auth = vi.hoisted(() => ({ isSessionExpired: false }))

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ login: vi.fn(), socialLogin: vi.fn(), isAuthenticated: false, user: null, isSessionExpired: auth.isSessionExpired }) }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: vi.fn() }) }))
vi.mock('@hooks/useConfirm', () => ({ useConfirm: () => ({ confirm: vi.fn() }) }))
vi.mock('@components/auth/AuthSocialButtons', () => ({ AuthSocialButtons: () => null }))
vi.mock('@components/auth/AuthEditorialPanel', () => ({ AuthEditorialPanel: () => null }))

it('keeps "Forgot your password?" in the keyboard order and names the brand with a capital', () => {
  render(<MemoryRouter><LoginPage /></MemoryRouter>)
  const forgot = screen.getByRole('link', { name: 'auth.forgotPassword' })
  expect(forgot).toHaveAttribute('href', '/forgot-password')
  expect(forgot).not.toHaveAttribute('tabindex')
  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('auth.welcomeTo Vinnot')
})

it('explains an expired session with its illustration above the sign-in form', () => {
  auth.isSessionExpired = true
  try {
    render(<MemoryRouter><LoginPage /></MemoryRouter>)
    expect(screen.getByRole('status')).toHaveTextContent('auth.sessionExpired')
    const art = screen.getByRole('presentation')
    expect(art).toHaveAttribute('src', illustrations.sessionExpired)
    expect(art).toHaveAttribute('alt', '')
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('auth.welcomeTo Vinnot')
  } finally {
    auth.isSessionExpired = false
  }
})

it('shows no session notice on a regular sign-in', () => {
  render(<MemoryRouter><LoginPage /></MemoryRouter>)
  expect(screen.queryByText('auth.sessionExpired')).toBeNull()
  expect(screen.queryByRole('presentation')).toBeNull()
})
