import { useCallback, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { emailActionSchema } from "@/domain/user/user.validators";
import { errorMessageKey } from "@/shared/i18n/localizeMessage";
import { useAccountActions } from "@/presentation/hooks/useAccountActions";

/**
 * Resend-verification form state for the account-link screens.
 *
 * With a known email (the one the person registered with) the typed field is ignored; otherwise the
 * typed address is trimmed and validated before anything is sent. `emailError` and `error` are
 * message keys the view translates. A press while a request is still running sends nothing.
 */
export function useResendVerification(knownEmail = "") {
  const { t } = useTranslation();
  const { resendVerification } = useAccountActions();
  const [email, setEmail] = useState("");
  const [emailError, setEmailError] = useState<string | null>(null);
  const [isSending, setIsSending] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const inFlight = useRef(false);

  const resend = useCallback(async () => {
    if (inFlight.current) return;
    const parsed = emailActionSchema.safeParse({ email: (knownEmail || email).trim() });
    if (!parsed.success) {
      setEmailError(parsed.error.issues[0]?.message ?? null);
      return;
    }
    inFlight.current = true;
    setEmailError(null);
    setError(null);
    setIsSending(true);
    try {
      setMessage(await resendVerification(parsed.data.email));
    } catch (reason) {
      setMessage(null);
      setError(errorMessageKey(reason, t("auth.accountActionError")));
    } finally {
      inFlight.current = false;
      setIsSending(false);
    }
  }, [email, knownEmail, resendVerification, t]);

  return { email, setEmail, emailError, isSending, message, error, resend };
}
