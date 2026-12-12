import { useEffect, type ReactNode } from 'react'
import { act, renderHook } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { AuthApiError, AuthValidationError, authService } from '@services/auth.service'
import { useRegisterViewModel } from './useRegisterViewModel'
import { useForgotPasswordViewModel } from './useAccountActionViewModels'

const mocks = vi.hoisted(() => ({ register: vi.fn(), socialLogin: vi.fn(), retry: vi.fn(), toast: vi.fn(), agreement: {} as Record<string, unknown> }))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ register: mocks.register, socialLogin: mocks.socialLogin }) }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))
vi.mock('@/presentation/hooks/useLegalAgreement', () => ({ useLegalAgreement: () => mocks.agreement }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))

const wrapper = ({ children }: { children: ReactNode }) => <MemoryRouter>{children}</MemoryRouter>
const registration = { username: 'tester', email: 'test@example.invalid', firstName: 'Test', lastName: 'User', password: 'StrongPassword123', confirmPassword: 'StrongPassword123' }
beforeEach(() => { vi.restoreAllMocks(); vi.clearAllMocks(); mocks.agreement = { selection: { version: 'v1' }, retry: mocks.retry } })

it('hides registration transport errors while keeping terms retry behavior', async () => {
  mocks.register.mockRejectedValue(new AuthApiError('server internal detail', 409, false, 'TERMS_VERSION_CHANGED'))
  const { result } = renderHook(useRegisterViewModel, { wrapper })
  await act(() => result.current.onSubmit(registration))
  expect(result.current.serverError).toBe('auth.errors.termsChanged')
  expect(mocks.retry).toHaveBeenCalledOnce()
})

it('localizes field errors and ignores unknown backend fields', async () => {
  mocks.register.mockRejectedValue(new AuthValidationError('raw failure', { email: ['technical constraint'], sqlColumn: ['private internals'] }))
  const { result } = renderHook(useRegisterViewModel, { wrapper })
  await act(() => result.current.onSubmit(registration))
  expect(result.current.serverError).toBe('auth.errors.validation')
  expect(result.current.getFieldState('email').error?.message).toBe('auth.errors.invalidField')
  expect(result.current.formState.errors).not.toHaveProperty('sqlColumn')
})

it('localizes unavailable password recovery errors and ends the loading state', async () => {
  vi.spyOn(authService, 'forgotPassword').mockRejectedValue(new AuthApiError('upstream failure', 503))
  const { result } = renderHook(useForgotPasswordViewModel, { wrapper })
  await act(() => result.current.onSubmit({ email: 'test@example.invalid' }))
  expect(result.current.message).toBe('auth.errors.unavailable')
  expect(result.current.status).toBe('error')
})


const seen = { location: null as null | ReturnType<typeof useLocation> }
function LocationProbe() {
  const location = useLocation()
  useEffect(() => { seen.location = location }, [location])
  return null
}
const registerWrapper = ({ children }: { children: ReactNode }) => (
  <MemoryRouter initialEntries={['/register?returnUrl=%2Fcellar']}>{children}<LocationProbe /></MemoryRouter>
)

it('sends the registered address in navigation state, never in the URL', async () => {
  mocks.register.mockResolvedValue({ email: 'test@example.invalid' })
  const { result } = renderHook(useRegisterViewModel, { wrapper: registerWrapper })
  await act(() => result.current.onSubmit(registration))
  expect(seen.location?.pathname).toBe('/register/success')
  expect(seen.location?.search).toBe('?returnUrl=%2Fcellar')
  expect(seen.location?.search).not.toContain('example.invalid')
  expect(seen.location?.state).toEqual({ email: 'test@example.invalid' })
})

it('asks for the terms instead of doing nothing when they are not accepted', async () => {
  mocks.agreement = { selection: undefined, error: false, retry: mocks.retry }
  const { result } = renderHook(useRegisterViewModel, { wrapper })
  expect(result.current.consentReminder).toBe(0)
  await act(() => result.current.onSubmit(registration))
  expect(result.current.consentReminder).toBe(1)
  expect(mocks.register).not.toHaveBeenCalled()
  await act(() => result.current.onSubmit(registration))
  expect(result.current.consentReminder).toBe(2)
})

it('ignores a second registration submit while the first is in flight', async () => {
  let finish!: (value: { email: string }) => void
  mocks.register.mockReturnValue(new Promise((resolve) => { finish = resolve }))
  const { result } = renderHook(useRegisterViewModel, { wrapper })
  let first!: Promise<void>
  act(() => {
    first = result.current.onSubmit(registration)
    void result.current.onSubmit(registration)
  })
  await act(async () => { finish({ email: 'test@example.invalid' }); await first })
  expect(mocks.register).toHaveBeenCalledOnce()
})

it('reads 400 INVALID_REQUEST field details as field errors', async () => {
  const { authClient } = await import('@api/clients/auth.client')
  const { HttpError } = await import('@infrastructure/http/errors')
  vi.spyOn(authClient, 'register').mockRejectedValue(new HttpError(400, 'INVALID_REQUEST', 'Invalid request', [{ field: 'username', message: 'size must be between 3 and 40' }]))
  await expect(authService.register('ab', 'test@example.invalid', 'StrongPassword123', 'Test', 'User')).rejects.toMatchObject({
    name: 'AuthValidationError', fieldErrors: { username: ['size must be between 3 and 40'] },
  })
})
