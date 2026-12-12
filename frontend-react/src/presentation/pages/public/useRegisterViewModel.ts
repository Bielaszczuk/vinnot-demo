import { authErrorMessage } from '@presentation/feedback/authErrorMessage'
import { useLocalizedMessage } from '@hooks/useLocalizedMessage'
import { useEffect, useState, useCallback, useRef } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { registerUserSchema, type RegisterUserInput } from '@domain/user/user.validators'
import { useAuth } from '@hooks/useAuth'
import { useToast } from '@hooks/useToast'
import { AuthApiError, AuthValidationError } from '@services/auth.service'
import { useLegalAgreement } from "@/presentation/hooks/useLegalAgreement"
import { useAuthReturnPath } from '@hooks/useAuthReturnPath'
import { socialAuthService } from '@services/socialAuth.service'

export function useRegisterViewModel() {
  const { t } = useTranslation()
  const agreement = useLegalAgreement("registration")
  const navigate = useNavigate()
  const { from, loginPath, returnSearch, onboardingPath } = useAuthReturnPath()
  const { register: authRegister, socialLogin, isAuthenticated, user } = useAuth()
  const { addToast } = useToast()

  const [serverError, setServerError] = useLocalizedMessage()
  const [visible, setVisible] = useState(false)
  const [busyProvider, setBusyProvider] = useState<string | null>(null)
  // Counts submits without accepted terms, so the terms box shows why and takes focus each time.
  const [consentReminder, setConsentReminder] = useState(0)
  const submitting = useRef(false)

  useEffect(() => {
    requestAnimationFrame(() => setVisible(true))
  }, [])

  const form = useForm<RegisterUserInput>({
    resolver: zodResolver(registerUserSchema),
    defaultValues: {
      username: '',
      email: '',
      password: '',
      confirmPassword: '',
      firstName: '',
      lastName: '',
    },
  })

  const onSubmit = useCallback(
    async (data: RegisterUserInput) => {
      setServerError(null)
      if (agreement.error) return
      if (!agreement.selection) {
        setConsentReminder((count) => count + 1)
        return
      }
      if (submitting.current) return
      submitting.current = true
      try {
        const result = await authRegister(
          data.username,
          data.email,
          data.password,
          data.firstName,
          data.lastName,
          agreement.selection,
        )
        addToast({ type: 'success', message: t('auth.verificationSent') })
        // The address travels in navigation state, never in the URL (history, logs, referrers).
        navigate(`/register/success${returnSearch}`, { replace: true, state: { email: result.email } })
      } catch (error) {
        setServerError((translate) => authErrorMessage(error, translate, 'register'))
        if (error instanceof AuthValidationError) {
          for (const [field, messages] of Object.entries(error.fieldErrors)) {
            if (messages.length > 0 && Object.hasOwn(registerUserSchema.shape, field)) {
              form.setError(field as keyof RegisterUserInput, {
                type: 'server',
                message: 'auth.errors.invalidField',
              })
            }
          }
        } else if (error instanceof AuthApiError) {
          if (error.code === "TERMS_VERSION_CHANGED") agreement.retry()
        }
      } finally {
        submitting.current = false
      }
    },
    [addToast, authRegister, form, navigate, t, agreement, returnSearch, setServerError],
  )

  const completeSocialLogin = useCallback(async (
    request: Parameters<typeof socialLogin>[0],
  ) => {
    setServerError(null)
    setBusyProvider(request.provider)
    try {
      const result = await socialLogin(request)
      addToast({ type: 'success', message: t('auth.loginSuccess') })
      navigate(result.user.onboardingCompleted ? from : onboardingPath, { replace: true })
    } catch (error) {
      setServerError((translate) => authErrorMessage(error, translate, 'social'))
    } finally {
      setBusyProvider(null)
    }
  }, [addToast, navigate, socialLogin, t, from, onboardingPath, setServerError])

  const handleProviderRequest = useCallback(async (provider: 'APPLE' | 'FACEBOOK') => {
    try {
      setBusyProvider(provider)
      await completeSocialLogin(await socialAuthService.acquire(provider))
    } catch (error) {
      setBusyProvider(null)
      setServerError((translate) => authErrorMessage(error, translate, 'social'))
    }
  }, [completeSocialLogin, setServerError])

  const handleGoogleCredential = useCallback((_provider: 'GOOGLE', token: string) => {
    void completeSocialLogin({ provider: 'GOOGLE', token })
  }, [completeSocialLogin])

  const handleProviderError = useCallback((provider: 'GOOGLE' | 'APPLE' | 'FACEBOOK') => {
    setServerError((translate) => translate('auth.socialLoginError', { provider }))
  }, [setServerError])

  return {
    t,
    agreement,
    consentReminder,
    isAuthenticated,
    authenticatedDestination: user?.onboardingCompleted === false ? onboardingPath : from,
    loginPath,
    serverError,
    visible,
    onSubmit,
    busyProvider,
    handleProviderRequest,
    handleGoogleCredential,
    handleProviderError,
    ...form,
  }
}
