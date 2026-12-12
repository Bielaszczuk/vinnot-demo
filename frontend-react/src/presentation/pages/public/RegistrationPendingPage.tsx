import { useAuthReturnPath } from '@hooks/useAuthReturnPath'
import { Link } from 'react-router-dom'
import { Button } from '@components/ui/Button'
import { Input } from '@components/ui/Input'
import { AuthActionLayout, AuthActionMessage } from '@components/auth/AuthActionLayout'
import { useRegistrationPendingViewModel } from './useAccountActionViewModels'

export function RegistrationPendingPage() {
  const { loginPath } = useAuthReturnPath()
  const { t, email, knownEmail, typedEmail, setTypedEmail, status, message, resend } = useRegistrationPendingViewModel()
  return (
    <AuthActionLayout
      illustration="emailLetter"
      title={t('auth.checkEmailTitle')}
      description={knownEmail ? t('auth.checkEmailDescription', { email: knownEmail }) : t('auth.resendVerificationDescription')}
    >
      {!knownEmail && (
        <Input
          label={t('auth.email')}
          type="email"
          autoComplete="email"
          value={typedEmail}
          onChange={(event) => setTypedEmail(event.target.value)}
        />
      )}
      <AuthActionMessage status={status} message={message} />
      <Button variant="secondary" size="lg" className="mt-5 w-full" disabled={!email} isLoading={status === 'loading'} onClick={() => void resend()}>
        {t('auth.resendVerification')}
      </Button>
      <Link to={loginPath} className="mt-6 block text-center text-sm font-semibold text-wine-700 hover:text-wine-800">{t('auth.backToLogin')}</Link>
    </AuthActionLayout>
  )
}
