import { useTranslation } from "react-i18next";
import { useVerifyEmailAction } from "@/presentation/hooks/useAccountActions";
import { VerificationStatusScreenView } from "./AccountActionViews";
import { AuthTextField } from "./AuthTextField";
import { useResendVerification } from "./useResendVerification";

type ResendEmailFieldProps = {
  form: ReturnType<typeof useResendVerification>;
};

function ResendEmailField({ form }: ResendEmailFieldProps) {
  const { t } = useTranslation();
  return (
    <AuthTextField
      label={t("auth.email")}
      icon="mail"
      placeholder={t("auth.emailPlaceholderExample")}
      value={form.email}
      onChangeText={form.setEmail}
      autoCapitalize="none"
      autoCorrect={false}
      keyboardType="email-address"
      textContentType="emailAddress"
      returnKeyType="send"
      onSubmitEditing={() => void form.resend()}
      error={form.emailError ? t(form.emailError) : undefined}
    />
  );
}

type VerifyEmailStatusScreenProps = {
  token: string;
  onBackToLogin: () => void;
};

/**
 * Verifies the email link's token. An invalid, used or expired link says so and offers a new one,
 * instead of staying on "validating". Mount it with `key={token}` so a second link starts over.
 */
export function VerifyEmailStatusScreen({ token, onBackToLogin }: VerifyEmailStatusScreenProps) {
  const { t } = useTranslation();
  const { isLoading, message, error } = useVerifyEmailAction(
    token,
    token ? t("auth.accountActionError") : t("auth.missingActionToken")
  );
  const resendForm = useResendVerification();

  if (error) {
    return (
      <VerificationStatusScreenView
        title={t("auth.verifyEmailFailedTitle")}
        description={t("auth.verifyEmailFailedDescription")}
        isLoading={resendForm.isSending}
        message={resendForm.message}
        error={resendForm.error ?? (resendForm.message ? null : error)}
        primaryLabel={t("auth.resendVerification")}
        onPrimary={() => void resendForm.resend()}
        secondaryLabel={t("auth.backToLogin")}
        onSecondary={onBackToLogin}
      >
        {!resendForm.message ? <ResendEmailField form={resendForm} /> : null}
      </VerificationStatusScreenView>
    );
  }

  return (
    <VerificationStatusScreenView
      title={t("auth.verifyEmailTitle")}
      description={message ? t("auth.verifyEmailDoneDescription") : t("auth.verifyEmailDescription")}
      isLoading={isLoading}
      message={message}
      error={null}
      primaryLabel={t("auth.signIn")}
      onPrimary={onBackToLogin}
    />
  );
}

type RegistrationPendingScreenProps = {
  /** Empty when sign-in used a username: the person types the email the link goes to. */
  knownEmail: string;
  onBackToLogin: () => void;
};

/** Waits for the email verification and resends the link on request. */
export function RegistrationPendingStatusScreen({ knownEmail, onBackToLogin }: RegistrationPendingScreenProps) {
  const { t } = useTranslation();
  const resendForm = useResendVerification(knownEmail);

  return (
    <VerificationStatusScreenView
      title={knownEmail ? t("auth.checkEmailTitle") : t("auth.verifyAccountTitle")}
      description={
        knownEmail ? t("auth.checkEmailDescription", { email: knownEmail }) : t("auth.verifyAccountDescription")
      }
      isLoading={resendForm.isSending}
      message={resendForm.message}
      error={resendForm.error}
      primaryLabel={t("auth.resendVerification")}
      onPrimary={() => void resendForm.resend()}
      secondaryLabel={t("auth.backToLogin")}
      onSecondary={onBackToLogin}
    >
      {!knownEmail && !resendForm.message ? <ResendEmailField form={resendForm} /> : null}
    </VerificationStatusScreenView>
  );
}
