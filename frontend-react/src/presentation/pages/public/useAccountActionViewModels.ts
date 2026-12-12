import { authErrorMessage } from '@presentation/feedback/authErrorMessage'
import { useLocalizedMessage } from '@hooks/useLocalizedMessage'
import { useCallback, useEffect, useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import {
  emailActionSchema,
  resetPasswordSchema,
  type EmailActionInput,
  type ResetPasswordInput,
} from '@domain/user/user.validators'
import {
  AuthApiError,
  authService,
  type PasswordResetTokenStatus,
} from '@services/auth.service'

type ActionStatus = 'idle' | 'loading' | 'success' | 'error'

export function useForgotPasswordViewModel() {
  const { t } = useTranslation()
  const [status, setStatus] = useState<ActionStatus>('idle')
  const [message, setMessage] = useLocalizedMessage()
  const form = useForm<EmailActionInput>({
    resolver: zodResolver(emailActionSchema),
    defaultValues: { email: '' },
  })

  const onSubmit = useCallback(async ({ email }: EmailActionInput) => {
    setStatus('loading')
    setMessage(null)
    try {
      await authService.forgotPassword(email)
      setMessage((translate) => translate('auth.resetLinkSent'))
      setStatus('success')
    } catch (error) {
      setMessage((translate) => authErrorMessage(error, translate, 'account'))
      setStatus('error')
    }
  }, [setMessage])

  return { t, status, message, onSubmit, ...form }
}

export function useResetPasswordViewModel() {
  const { t } = useTranslation()
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') ?? ''
  const [tokenStatus, setTokenStatus] = useState<PasswordResetTokenStatus | null>(
    token ? null : 'INVALID',
  )
  const [status, setStatus] = useState<ActionStatus>(token ? 'loading' : 'error')
  const [message, setMessage] = useLocalizedMessage(
    (translate) => translate(token ? 'auth.validatingResetLink' : 'auth.missingActionToken'),
  )
  const validationStarted = useRef(false)
  const form = useForm<ResetPasswordInput>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { password: '', confirmPassword: '' },
  })

  useEffect(() => {
    if (!token || validationStarted.current) return
    validationStarted.current = true
    void authService.validatePasswordResetToken(token)
      .then(({ status: nextTokenStatus }) => {
        setTokenStatus(nextTokenStatus)
        if (nextTokenStatus === 'VALID') {
          setMessage(null)
          setStatus('idle')
          return
        }
        const messageKey = nextTokenStatus === 'USED'
          ? 'auth.resetLinkUsed'
          : nextTokenStatus === 'EXPIRED'
            ? 'auth.resetLinkExpired'
            : 'auth.resetLinkInvalid'
        setMessage((translate) => translate(messageKey))
        setStatus('error')
      })
      .catch((error: unknown) => {
        setMessage((translate) => authErrorMessage(error, translate, 'account'))
        setStatus('error')
      })
  }, [t, token, setMessage])

  const onSubmit = useCallback(async ({ password }: ResetPasswordInput) => {
    if (!token) return
    setStatus('loading')
    setMessage(null)
    try {
      await authService.resetPassword(token, password)
      setMessage((translate) => translate('auth.passwordResetDone'))
      setStatus('success')
    } catch (error) {
      if (error instanceof AuthApiError && error.code === 'INVALID_OR_EXPIRED_TOKEN') {
        setTokenStatus('INVALID')
        setMessage((translate) => translate('auth.resetLinkInvalid'))
        setStatus('error')
        return
      }
      setMessage((translate) => authErrorMessage(error, translate, 'account'))
      setStatus('error')
    }
  }, [token, setMessage])

  return { t, tokenStatus, status, message, onSubmit, ...form }
}

export function useVerifyEmailViewModel() {
  const { t } = useTranslation()
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') ?? ''
  const [status, setStatus] = useState<ActionStatus>(token ? 'loading' : 'error')
  const [message, setMessage] = useLocalizedMessage(
    (translate) => translate(token ? 'auth.verifyingEmail' : 'auth.missingActionToken'),
  )
  const requestStarted = useRef(false)

  useEffect(() => {
    if (!token || requestStarted.current) return
    requestStarted.current = true
    void authService.verifyEmail(token)
      .then(() => {
        setMessage((translate) => translate('auth.emailVerified'))
        setStatus('success')
      })
      .catch((error: unknown) => {
        setMessage((translate) => authErrorMessage(error, translate, 'account'))
        setStatus('error')
      })
  }, [t, token, setMessage])

  return { t, status, message }
}

export function useConfirmEmailChangeViewModel() {
  const { t } = useTranslation()
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') ?? ''
  const [status, setStatus] = useState<ActionStatus>(token ? 'loading' : 'error')
  const [message, setMessage] = useLocalizedMessage(
    (translate) => translate(token ? 'auth.confirmingEmailChange' : 'auth.missingActionToken'),
  )
  const requestStarted = useRef(false)

  useEffect(() => {
    if (!token || requestStarted.current) return
    requestStarted.current = true
    void authService.confirmEmailChange(token)
      .then(() => {
        setMessage((translate) => translate('auth.emailChangeConfirmed'))
        setStatus('success')
      })
      .catch((error: unknown) => {
        setMessage((translate) => authErrorMessage(error, translate, 'account'))
        setStatus('error')
      })
  }, [t, token, setMessage])

  return { t, status, message }
}

export function useRegistrationPendingViewModel() {
  const { t } = useTranslation()
  const location = useLocation()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const legacyEmail = searchParams.get('email')
  const stateEmail = (location.state as { email?: unknown } | null)?.email
  // The address arrives in navigation state; an older `?email=` link is moved there and dropped from the URL.
  const knownEmail = typeof stateEmail === 'string' ? stateEmail : legacyEmail ?? ''
  const [typedEmail, setTypedEmail] = useState('')
  const [status, setStatus] = useState<ActionStatus>('idle')
  const [message, setMessage] = useLocalizedMessage()

  useEffect(() => {
    if (legacyEmail === null) return
    const params = new URLSearchParams(searchParams)
    params.delete('email')
    const query = params.toString()
    navigate({ pathname: location.pathname, search: query ? `?${query}` : '' }, { replace: true, state: { email: legacyEmail } })
  }, [legacyEmail, location.pathname, navigate, searchParams])

  const email = knownEmail || typedEmail.trim()

  const resend = useCallback(async () => {
    if (!email) {
      setStatus('error')
      setMessage((translate) => translate('auth.missingVerificationEmail'))
      return
    }
    if (!knownEmail && !emailActionSchema.safeParse({ email }).success) {
      setStatus('error')
      setMessage((translate) => translate('auth.invalidEmail'))
      return
    }
    setStatus('loading')
    setMessage(null)
    try {
      await authService.resendVerification(email)
      setMessage((translate) => translate('auth.verificationSent'))
      setStatus('success')
    } catch (error) {
      setMessage((translate) => authErrorMessage(error, translate, 'account'))
      setStatus('error')
    }
  }, [email, knownEmail, setMessage])

  return { t, email, knownEmail, typedEmail, setTypedEmail, status, message, resend }
}
