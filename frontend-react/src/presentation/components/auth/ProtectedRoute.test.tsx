import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { ProtectedRoute } from './ProtectedRoute'

const auth = vi.hoisted(() => ({ isAuthenticated: false, isInitializing: false, signedOutFrom: null as string | null }))
vi.mock('@hooks/useAuth', () => ({
  useAuth: () => ({ isAuthenticated: auth.isAuthenticated, isInitializing: auth.isInitializing, hasAnyRole: () => false }),
}))
vi.mock('@stores/auth.store', () => ({
  useAuthStore: (select: (state: { signedOutFrom: string | null }) => unknown) => select({ signedOutFrom: auth.signedOutFrom }),
}))

function Where() {
  const location = useLocation()
  return <p>at:{location.pathname}{location.search}</p>
}

function renderAt(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/profile" element={<ProtectedRoute><p>private</p></ProtectedRoute>} />
        <Route path="*" element={<Where />} />
      </Routes>
    </MemoryRouter>,
  )
}

beforeEach(() => {
  auth.isAuthenticated = false
  auth.signedOutFrom = null
})

it('asks an anonymous visitor to sign in and come back to the page', () => {
  renderAt('/profile?tab=account')
  expect(screen.getByText('at:/login?returnUrl=%2Fprofile%3Ftab%3Daccount')).toBeInTheDocument()
})

it('sends the person home after they signed out, deactivated or deleted the account on this page', () => {
  auth.signedOutFrom = '/profile'
  renderAt('/profile')
  expect(screen.getByText('at:/')).toBeInTheDocument()
})

it('still asks to sign in for a page other than the one the person left', () => {
  auth.signedOutFrom = '/wines'
  renderAt('/profile')
  expect(screen.getByText('at:/login?returnUrl=%2Fprofile')).toBeInTheDocument()
})
