import { renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { useForgetSignOutOrigin } from './useForgetSignOutOrigin'

const store = vi.hoisted(() => ({ signedOutFrom: null as string | null, forgetSignOut: vi.fn() }))
vi.mock('@stores/auth.store', () => ({ useAuthStore: (select: (state: typeof store) => unknown) => select(store) }))

const at = (path: string) => ({ children }: { children: ReactNode }) => <MemoryRouter initialEntries={[path]}>{children}</MemoryRouter>

beforeEach(() => {
  store.signedOutFrom = null
  store.forgetSignOut.mockClear()
})

it('forgets the sign-out page once the person is somewhere else', () => {
  store.signedOutFrom = '/profile'
  renderHook(useForgetSignOutOrigin, { wrapper: at('/') })
  expect(store.forgetSignOut).toHaveBeenCalledOnce()
})

it('keeps it while still on that page, or when nothing was remembered', () => {
  store.signedOutFrom = '/profile'
  renderHook(useForgetSignOutOrigin, { wrapper: at('/profile') })
  store.signedOutFrom = null
  renderHook(useForgetSignOutOrigin, { wrapper: at('/') })
  expect(store.forgetSignOut).not.toHaveBeenCalled()
})
