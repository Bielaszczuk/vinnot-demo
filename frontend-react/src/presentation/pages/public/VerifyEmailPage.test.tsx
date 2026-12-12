import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { AuthApiError, authService } from '@services/auth.service'
import { VerifyEmailPage } from './VerifyEmailPage'
import { illustrations } from '@shared/illustrations'

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
beforeEach(() => vi.restoreAllMocks())

const mount = (path: string) => render(<MemoryRouter initialEntries={[path]}><VerifyEmailPage /></MemoryRouter>)

it('offers a new link and sign-in after an invalid or used token, and stops saying it is validating', async () => {
  vi.spyOn(authService, 'verifyEmail').mockRejectedValue(new AuthApiError('used', 400, false, 'INVALID_OR_EXPIRED_TOKEN'))
  mount('/verify-email?token=used')
  expect(await screen.findByRole('link', { name: 'auth.requestNewVerification' })).toHaveAttribute('href', '/register/success')
  expect(screen.getByRole('link', { name: 'auth.signIn' })).toHaveAttribute('href', '/login')
  expect(screen.getByText('auth.verifyEmailFailedDescription')).toBeInTheDocument()
  expect(screen.queryByText('auth.verifyEmailDescription')).toBeNull()
})

it('keeps the sign-in action after a verified email', async () => {
  vi.spyOn(authService, 'verifyEmail').mockResolvedValue('ok')
  mount('/verify-email?token=good')
  expect(await screen.findByText('auth.verifyEmailDoneDescription')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'auth.signIn' })).toHaveAttribute('href', '/login')
  expect(screen.queryByRole('link', { name: 'auth.requestNewVerification' })).toBeNull()
})

it('says it is validating while the check runs', () => {
  vi.spyOn(authService, 'verifyEmail').mockReturnValue(new Promise(() => {}))
  mount('/verify-email?token=slow')
  expect(screen.getByText('auth.verifyEmailDescription')).toBeInTheDocument()
})

it('shows the letter illustration of email actions', () => {
  vi.spyOn(authService, 'verifyEmail').mockReturnValue(new Promise(() => {}))
  mount('/verify-email?token=pending')
  expect(document.querySelector('main img')).toHaveAttribute('src', illustrations.emailLetter)
})
