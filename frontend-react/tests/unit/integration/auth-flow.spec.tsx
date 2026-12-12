/**
 * Integration test — Login flow → Authenticated navigation
 *
 * Verifies that after login, the user can reach protected routes.
 */
import { render, screen } from '@testing-library/react'
import { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { describe, it, expect, vi, beforeAll, afterAll, beforeEach } from 'vitest'
import { App } from '@app/App'
import { i18nReady } from '@i18n/index'
import { useAuthStore } from '@stores/auth.store'
import { authService } from '@services/auth.service'
import type { UserRole } from '@domain/user/user.types'
import { http } from '@infrastructure/http/http'

// Pages are lazy chunks: the first visit imports and transforms the page, which takes over a second when the
// whole suite runs with coverage on a busy machine, beyond Testing Library's default 1 s wait.
const LAZY_ROUTE = { timeout: 10_000 }

vi.mock('@/application/services/legal.service', () => ({
  legalService: { status: vi.fn().mockResolvedValue({ required: false, acceptedAt: "2026-09-27", document: { version: "v1", acceptanceRevision: "r1", locale: "es", contentHash: "a".repeat(64), title: "Terms", summary: "", sections: [] } }) },
}))
vi.mock('@services/auth.service', () => ({
  hasPendingBrowserLogout: () => false,
  authService: {
    getCurrentUser: vi.fn().mockRejectedValue(new Error('no session')),
    login: vi.fn().mockResolvedValue({
      user: {
        id: '1',
        email: 'user@vinnot.local',
        name: 'Test User',
        username: 'testuser',
        avatar: null,
        roles: ['ROLE_USER'],
        isVerified: true,
        onboardingCompleted: true,
        preferences: {
          favoriteWineTypes: [],
          favoriteRegions: [],
          priceRange: null,
          notifications: { email: true, push: false, events: true, recommendations: true, newsletter: false },
          locale: 'es-AR',
          theme: 'system' as const,
        },
        createdAt: new Date(),
        updatedAt: new Date(),
      },
      tokens: { accessToken: 'mock-access-token', refreshToken: 'mock-refresh-token', expiresIn: 3600 },
    }),
    register: vi.fn(),
    logout: vi.fn().mockResolvedValue(undefined),
    refreshToken: vi.fn(),
    restoreSession: vi.fn().mockResolvedValue(null),
  },
  AuthApiError: class AuthApiError extends Error {
    statusCode: number
    isSessionExpired: boolean
    constructor(m: string, s = 500, e = false) {
      super(m); this.name = 'AuthApiError'; this.statusCode = s; this.isSessionExpired = e
    }
  },
  AuthValidationError: class AuthValidationError extends Error {
    fieldErrors: Record<string, string[]>
    constructor(m: string, f: Record<string, string[]> = {}) {
      super(m); this.name = 'AuthValidationError'; this.fieldErrors = f
    }
  },
}))

describe('Login → Authenticated Navigation', () => {
  // The pages also ask the API for data. Without a stub jsdom sends those requests to http://localhost:3000,
  // so a local dev server there decided their timing. They fail at once as offline, as in CI.
  const originalAdapter = http.defaults.adapter
  beforeAll(async () => {
    http.defaults.adapter = (config: InternalAxiosRequestConfig) =>
      Promise.reject(new AxiosError('Network Error', AxiosError.ERR_NETWORK, config))
    await i18nReady
  })
  afterAll(() => {
    http.defaults.adapter = originalAdapter
  })

  beforeEach(() => {
    vi.mocked(authService.getCurrentUser).mockReset().mockRejectedValue(new Error('no session'))
    useAuthStore.setState({
      user: null,
      accessToken: null,
      refreshToken: null,
      isInitializing: false,
      isSessionExpired: false,
    })
  })

  it('shows login page at /login route', async () => {
    window.history.pushState({}, '', '/login')
    render(<App />)
    expect(await screen.findByText(/Bienvenido a/i, {}, LAZY_ROUTE)).toBeInTheDocument()
  })

  it('redirects unauthenticated users from /cellar to /login', async () => {
    window.history.pushState({}, '', '/cellar')
    render(<App />)

    // Should redirect to login (ProtectedRoute)
    expect(await screen.findByText(/Bienvenido a/i, {}, LAZY_ROUTE)).toBeInTheDocument()
  })

  it('allows authenticated users to access /cellar', async () => {
    const authenticatedUser = {
      id: '1',
      email: 'user@test.com',
      firstName: 'Test',
      lastName: '',
      name: 'Test',
      username: 'test',
      avatar: null,
      roles: ['ROLE_USER' as UserRole],
      isVerified: true,
      hasSocialIdentity: false,
      hasPassword: true,
      socialProviders: [],
      onboardingCompleted: true,
      preferences: {
        favoriteWineTypes: [],
        favoriteRegions: [],
        priceRange: null,
        notifications: { email: true, push: false, events: true, recommendations: true, newsletter: false },
        locale: 'es-AR',
        theme: 'system' as const,
      },
      createdAt: new Date(),
      updatedAt: new Date(),
    }

    vi.mocked(authService.getCurrentUser).mockResolvedValueOnce(authenticatedUser)

    useAuthStore.setState({
      user: {
        ...authenticatedUser,
      },
      accessToken: 'valid-token',
      refreshToken: 'refresh-token',
      isInitializing: false,
    })

    window.history.pushState({}, '', '/cellar')
    render(<App />)

    // Should see the cellar page (not login)
    expect(await screen.findByText(/colección personal de vinos/i, {}, LAZY_ROUTE)).toBeInTheDocument()
  })

  it('redirects non-admin users from /admin to /forbidden', async () => {
    useAuthStore.setState({
      user: {
        id: '1',
        email: 'user@test.com',
        firstName: 'Test',
        lastName: '',
        name: 'Test',
        username: 'test',
        avatar: null,
        roles: ['ROLE_USER'],
        isVerified: true,
        hasSocialIdentity: false,
        hasPassword: true,
        socialProviders: [],
        onboardingCompleted: true,
        preferences: {
          favoriteWineTypes: [],
          favoriteRegions: [],
          priceRange: null,
          notifications: { email: true, push: false, events: true, recommendations: true, newsletter: false },
          locale: 'es-AR',
          theme: 'system' as const,
        },
        createdAt: new Date(),
        updatedAt: new Date(),
      },
      accessToken: 'valid-token',
      refreshToken: 'refresh-token',
      isInitializing: false,
    })

    vi.mocked(authService.getCurrentUser).mockResolvedValueOnce(useAuthStore.getState().user!)
    window.history.pushState({}, '', '/admin')
    render(<App />)

    // Should redirect to forbidden
    expect(await screen.findByRole('heading', { name: 'No tenés acceso a esta sección' }, LAZY_ROUTE)).toBeInTheDocument()
  })
})
