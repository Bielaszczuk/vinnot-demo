import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { createInstance } from 'i18next'
import { I18nextProvider, initReactI18next } from 'react-i18next'
import { beforeEach, expect, it, vi } from 'vitest'
import es from '@i18n/locales/es-AR.json'
import { CompleteProfilePage } from './CompleteProfilePage'
import { illustrations } from '@shared/illustrations'

const complete = vi.hoisted(() => vi.fn())
const auth = vi.hoisted(() => ({ user: { username: 'vinnoter', onboardingCompleted: false } }))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => auth }))
vi.mock('@hooks/queries/user/useCompleteOnboarding', () => ({ useCompleteOnboarding: () => ({ mutateAsync: complete, isPending: false }) }))

beforeEach(() => { auth.user = { username: 'vinnoter', onboardingCompleted: false } })

async function mount() {
  const i18n = createInstance()
  await i18n.use(initReactI18next).init({ lng: 'es-AR', resources: { 'es-AR': { translation: es } } })
  render(<I18nextProvider i18n={i18n}><MemoryRouter><CompleteProfilePage /></MemoryRouter></I18nextProvider>)
}

it('explains a taken username in Spanish instead of the backend message', async () => {
  complete.mockRejectedValue({ status: 409, code: 'USERNAME_ALREADY_EXISTS', message: 'Username already exists' })
  await mount()
  fireEvent.change(screen.getByLabelText(es.socialOnboarding.username), { target: { value: 'ana_vino' } })
  fireEvent.click(screen.getByRole('button', { name: es.socialOnboarding.continue }))
  expect(await screen.findByText(es.auth.errors.usernameTaken)).toBeInTheDocument()
  expect(screen.queryByText('Username already exists')).toBeNull()
})

it('names the broken character rule for a username with an emoji, not only the length', async () => {
  await mount()
  fireEvent.change(screen.getByLabelText(es.socialOnboarding.username), { target: { value: 'ana😀' } })
  fireEvent.click(screen.getByRole('button', { name: es.socialOnboarding.continue }))
  expect(screen.getByText(es.auth.usernameInvalid)).toBeInTheDocument()
  expect(complete).not.toHaveBeenCalled()
})

it('sends a finished account on to its destination instead of offering onboarding again', async () => {
  auth.user = { username: 'ana', onboardingCompleted: true }
  const i18n = createInstance()
  await i18n.use(initReactI18next).init({ lng: 'es-AR', resources: { 'es-AR': { translation: es } } })
  render(
    <I18nextProvider i18n={i18n}>
      <MemoryRouter initialEntries={['/complete-profile?returnUrl=%2Fcellar']}>
        <Routes>
          <Route path="/complete-profile" element={<CompleteProfilePage />} />
          <Route path="/cellar" element={<p>Cellar page</p>} />
        </Routes>
      </MemoryRouter>
    </I18nextProvider>,
  )
  expect(screen.getByText('Cellar page')).toBeInTheDocument()
  expect(screen.queryByText(es.socialOnboarding.title)).toBeNull()
})

it('welcomes the new account with the vineyard illustration', async () => {
  await mount()
  expect(document.querySelector('main img')).toHaveAttribute('src', illustrations.winery)
})
