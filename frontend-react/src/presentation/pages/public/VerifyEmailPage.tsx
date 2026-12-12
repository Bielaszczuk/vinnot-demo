import { Link } from 'react-router-dom'
import { AuthActionLayout, AuthActionMessage } from '@components/auth/AuthActionLayout'
import { useVerifyEmailViewModel } from './useAccountActionViewModels'

const DESCRIPTION_KEYS = {
  loading: 'auth.verifyEmailDescription',
  success: 'auth.verifyEmailDoneDescription',
  error: 'auth.verifyEmailFailedDescription',
  idle: 'auth.verifyEmailDescription',
} as const

const primaryLink = 'mt-6 block rounded-xl bg-wine-700 px-5 py-3 text-center text-sm font-semibold text-white hover:bg-wine-800'

export function VerifyEmailPage() {
  const { t, status, message } = useVerifyEmailViewModel()
  return (
    <AuthActionLayout illustration="emailLetter" title={t('auth.verifyEmailTitle')} description={t(DESCRIPTION_KEYS[status])}>
      <AuthActionMessage status={status} message={message} />
      {status === 'success' && <Link to="/login" className={primaryLink}>{t('auth.signIn')}</Link>}
      {status === 'error' && (
        <>
          <Link to="/register/success" className={primaryLink}>{t('auth.requestNewVerification')}</Link>
          <Link to="/login" className="mt-4 block text-center text-sm font-semibold text-wine-700 hover:text-wine-800">{t('auth.signIn')}</Link>
        </>
      )}
    </AuthActionLayout>
  )
}
