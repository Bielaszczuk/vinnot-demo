import { useCallback, useRef, useState } from "react";
import { useRouter, type Href } from "expo-router";
import { useAuth } from "@/presentation/hooks/useAuth";

/** Where a deliberate sign-out lands: the public welcome, not the sign-in form. */
export const SIGNED_OUT_ROUTE = "/(onboarding)/welcome" as Href;
const SIGN_IN_ROUTE = "/(auth)/login" as Href;

/**
 * Deliberate exits from the account (sign out, deactivation, deletion). They forget the
 * remembered destination, so the next sign-in starts fresh, and land on the public welcome.
 * `signingOut` stays true while the sign-out runs, and a second tap does nothing.
 */
export function useSignOut() {
  const router = useRouter();
  const { logout, clearSession, clearReturnPath } = useAuth();
  const [signingOut, setSigningOut] = useState(false);
  const inFlight = useRef(false);

  const leave = useCallback(
    async (end: () => Promise<void>) => {
      await end();
      // The guard remembers the screen it was on when the session ended; a deliberate exit forgets it.
      clearReturnPath?.();
      router.replace(SIGNED_OUT_ROUTE);
    },
    [clearReturnPath, router],
  );

  /**
   * The server already ended every session (a password change): end this one too and open the
   * sign-in form, keeping the screen to return to after signing in again.
   */
  const restartSession = useCallback(async () => {
    await clearSession();
    router.replace(SIGN_IN_ROUTE);
  }, [clearSession, router]);

  const signOut = useCallback(async () => {
    if (inFlight.current) return;
    inFlight.current = true;
    setSigningOut(true);
    try {
      await leave(logout);
    } finally {
      inFlight.current = false;
      setSigningOut(false);
    }
  }, [leave, logout]);

  /** After the server already closed the account (deactivated or deleted): end the local session. */
  const leaveClosedAccount = useCallback(() => leave(clearSession), [leave, clearSession]);

  return { signOut, signingOut, leaveClosedAccount, restartSession };
}
