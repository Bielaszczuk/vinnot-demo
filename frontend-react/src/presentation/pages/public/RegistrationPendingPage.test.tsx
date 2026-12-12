import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { RegistrationPendingPage } from './RegistrationPendingPage'
import { illustrations } from '@shared/illustrations'

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string, options?: { email?: string }) => options?.email ? `${key}:${options.email}` : key }) }))

it('names the address it got in navigation state', () => {
  render(<MemoryRouter initialEntries={[{ pathname: '/register/success', state: { email: 'ana@example.invalid' } }]}><RegistrationPendingPage /></MemoryRouter>)
  expect(screen.getByText('auth.checkEmailDescription:ana@example.invalid')).toBeInTheDocument()
  expect(screen.queryByLabelText('auth.email')).toBeNull()
})

it('asks for the address when it arrives without one', () => {
  render(<MemoryRouter initialEntries={['/register/success']}><RegistrationPendingPage /></MemoryRouter>)
  expect(screen.getByText('auth.resendVerificationDescription')).toBeInTheDocument()
  expect(screen.getByLabelText('auth.email')).toHaveAttribute('type', 'email')
  expect(screen.getByRole('button', { name: 'auth.resendVerification' })).toBeDisabled()
})

it('shows the letter illustration while waiting for the confirmation email', () => {
  render(<MemoryRouter initialEntries={['/register/success']}><RegistrationPendingPage /></MemoryRouter>)
  expect(document.querySelector('main img')).toHaveAttribute('src', illustrations.emailLetter)
})
