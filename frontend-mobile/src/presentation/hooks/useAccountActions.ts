import { useEffect, useMemo, useReducer, useRef } from "react";
import { authService } from "@/application/services/auth.service";
import { socialAuthService } from "@/application/services/socialAuth.service";
import { passwordResetLinkMessage } from "@/domain/user/auth.messages";
import { errorMessageKey } from "@/shared/i18n/localizeMessage";

/** Presentation facade for public account actions used by Expo Router shells. */
export function useAccountActions() {
  return useMemo(
    () => ({
      acquireSocialCredential: socialAuthService.acquire,
      acquireAppleAccountDeletionCredential:
        socialAuthService.acquireAppleAccountDeletionCredential,
      forgotPassword: authService.forgotPassword,
      resetPassword: authService.resetPassword,
      verifyEmail: authService.verifyEmail,
      resendVerification: authService.resendVerification,
    }),
    [],
  );
}

/**
 * Verifies the link's token once. A second link opened while the screen is mounted brings a new
 * token: it is verified too, and the answer for the earlier token is ignored.
 */
export function useVerifyEmailAction(token: string, fallbackMessage: string) {
  const started = useRef<string | null>(null);
  const [state, dispatch] = useReducer(
    (
      _state: { isLoading: boolean; message: string | null; error: string | null },
      action:
        | { type: "start" }
        | { type: "success"; message: string }
        | { type: "error"; message: string },
    ) =>
      action.type === "start"
        ? { isLoading: true, message: null, error: null }
        : action.type === "success"
          ? { isLoading: false, message: action.message, error: null }
          : { isLoading: false, message: null, error: action.message },
    {
      isLoading: Boolean(token),
      message: null,
      error: token ? null : fallbackMessage,
    },
  );

  useEffect(() => {
    if (!token || started.current === token) return;
    const isFirst = started.current === null;
    started.current = token;
    if (!isFirst) dispatch({ type: "start" });
    void authService
      .verifyEmail(token)
      .then((message) => {
        if (started.current === token) dispatch({ type: "success", message });
      })
      .catch((reason: unknown) => {
        if (started.current !== token) return;
        dispatch({
          type: "error",
          message: errorMessageKey(reason, fallbackMessage),
        });
      });
  }, [fallbackMessage, token]);

  return state;
}

type ResetLinkState = { isChecking: boolean; error: string | null };

/**
 * Checks a reset-password link before the form is shown, so an expired, used
 * or invalid link explains itself instead of failing on submit. A second link
 * opened while the screen is mounted is checked again and the earlier answer
 * is ignored.
 */
export function usePasswordResetLink(
  token: string,
  missingTokenMessage: string,
): ResetLinkState {
  const started = useRef<string | null>(null);
  const [state, dispatch] = useReducer(
    (_state: ResetLinkState, next: ResetLinkState) => next,
    { isChecking: Boolean(token), error: token ? null : missingTokenMessage },
  );

  useEffect(() => {
    if (!token || started.current === token) return;
    const isFirst = started.current === null;
    started.current = token;
    if (!isFirst) dispatch({ isChecking: true, error: null });
    void authService
      .validatePasswordResetToken(token)
      .then((status) => {
        if (started.current === token) dispatch({ isChecking: false, error: passwordResetLinkMessage(status) });
      })
      .catch((reason: unknown) => {
        if (started.current !== token) return;
        dispatch({
          isChecking: false,
          error: errorMessageKey(reason, missingTokenMessage),
        });
      });
  }, [missingTokenMessage, token]);

  return state;
}
