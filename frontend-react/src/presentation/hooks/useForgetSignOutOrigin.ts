import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import { useAuthStore } from '@stores/auth.store'

/**
 * Once the person leaves the page they signed out from, guards go back to asking them to sign in
 * for protected pages (with the page as `returnUrl`).
 */
export function useForgetSignOutOrigin(): void {
  const { pathname } = useLocation()
  const signedOutFrom = useAuthStore((state) => state.signedOutFrom)
  const forgetSignOut = useAuthStore((state) => state.forgetSignOut)
  useEffect(() => {
    if (signedOutFrom && signedOutFrom !== pathname) forgetSignOut()
  }, [pathname, signedOutFrom, forgetSignOut])
}
