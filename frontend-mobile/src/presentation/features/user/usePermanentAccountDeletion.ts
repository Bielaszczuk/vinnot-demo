import { useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { errorMessageKey } from "@/shared/i18n/localizeMessage";
import { isIdentityConfirmationCancelled } from "@/application/services/reauthentication.service";
import { useAuth } from "@/presentation/hooks/useAuth";
import { useAccountActions } from "@/presentation/hooks/useAccountActions";
import { useSignOut } from "@/presentation/hooks/useSignOut";
import { useDeleteAccount } from "@/presentation/hooks/queries/user";
import { useToast } from "@/presentation/providers/ToastProvider";

/**
 * Keeps confirmation, Apple reauthorization and deletion out of the route shell. A failure is
 * kept as `error` for the dialog to show (a toast would sit dimmed behind its overlay); closing
 * the identity prompt is a cancel, not a failure.
 */
export function usePermanentAccountDeletion(onDeleted: () => void) {
  const { t } = useTranslation();
  const { user } = useAuth();
  const { leaveClosedAccount } = useSignOut();
  const { acquireAppleAccountDeletionCredential } = useAccountActions();
  const deletion = useDeleteAccount();
  const { showSuccess } = useToast();
  const [visible, setVisible] = useState(false);
  const [text, setText] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const inFlight = useRef(false);
  const phrase = t("profile.deleteAccountPhrase");
  const matches = text.trim() === phrase;

  const open = () => {
    if (inFlight.current || !user) return;
    setText("");
    setError(null);
    setVisible(true);
  };
  const close = () => {
    if (inFlight.current) return;
    setVisible(false);
    setText("");
    setError(null);
  };
  const submit = async () => {
    if (!visible || !matches || inFlight.current || !user) return;
    inFlight.current = true;
    setBusy(true);
    setError(null);
    try {
      const credential = user.socialProviders.includes("APPLE")
        ? await acquireAppleAccountDeletionCredential()
        : {};
      await deletion.mutateAsync(credential);
      setVisible(false);
      setText("");
      onDeleted();
      showSuccess(t("profile.toastAccountDeleted"));
      await leaveClosedAccount();
    } catch (reason) {
      if (isIdentityConfirmationCancelled(reason)) return;
      const code = (reason as { code?: unknown } | null)?.code;
      setError(code === "ORGANIZER_HAS_UPCOMING_PAID_EVENTS"
        ? t("profile.toastDeleteBlockedByPaidEvents")
        : t(errorMessageKey(reason, "profile.toastAccountDeletionError")));
    } finally {
      inFlight.current = false;
      setBusy(false);
    }
  };
  return { visible, text, setText, busy, error, phrase, matches, open, close, submit };
}
