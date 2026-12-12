import { useRef } from "react";
import { Pressable, StyleSheet, Text, View, type TextInputInstance } from "react-native";
import { Controller, type Control, type FieldErrors } from "react-hook-form";
import { Link } from "expo-router";
import { useTranslation } from "react-i18next";
import { localizeMessage } from "@/shared/i18n/localizeMessage";
import { FeedbackNotice } from "@/presentation/components/ui/FeedbackNotice";
import { EmptyState, type IllustrationKey } from "@/presentation/components/ui/Feedback";
import { useShortScreen } from "@/presentation/hooks/ui/useShortScreen";
import { AUTH_ERROR_MESSAGES } from "@/domain/user/auth.messages";
import type { LoginUserInput } from "@/domain/user/user.validators";
import type { SocialProvider } from "@/domain/user/social-provider";
import { AuthButton } from "./AuthButton";
import { AuthLayout } from "./AuthLayout";
import { AuthSocialButtons } from "./AuthSocialButtons";
import { AuthTextField } from "./AuthTextField";
import { authColors, authFonts } from "./authTheme";
import { fontSizes } from "@/shared/theme/typography";

/** Sign-in errors that block the account for now: drawn with art next to a short heading. */
const BLOCKED_SIGN_IN: Record<string, { illustration: IllustrationKey; title: string }> = {
  [AUTH_ERROR_MESSAGES.accountLocked]: { illustration: "forbidden", title: "auth.blockedStates.accountLocked" },
  [AUTH_ERROR_MESSAGES.temporarilyLocked]: { illustration: "rateLimit", title: "auth.blockedStates.temporarilyLocked" },
};

type Props = {
  control: Control<LoginUserInput>;
  errors: FieldErrors<LoginUserInput>;
  isSubmitting: boolean;
  busyProvider: SocialProvider | null;
  serverError: string | null;
  /** Why sign-in is needed: a signed-out link to a protected screen is waiting. */
  destinationNotice?: string | null;
  /** The previous session ended because it could not be renewed. */
  sessionExpired?: boolean;
  onSubmit: () => void;
  onSocial: (provider: SocialProvider) => void;
  onForgotPassword: () => void;
};

export function LoginScreenView({
  control,
  errors,
  isSubmitting,
  busyProvider,
  serverError,
  destinationNotice = null,
  sessionExpired = false,
  onSubmit,
  onSocial,
  onForgotPassword,
}: Props) {
  const { t } = useTranslation();
  const passwordRef = useRef<TextInputInstance>(null);
  const blocked = serverError ? BLOCKED_SIGN_IN[serverError] : undefined;
  const showSessionExpired = sessionExpired && !serverError;
  // On a 667-point iPhone SE the stacked art would push the fields and Sign in below the fold.
  const inlineState = useShortScreen();
  // A blocked state adds a heading row and an alert card: tighten both so Sign in still fits.
  const tightBlocked = inlineState && blocked !== undefined;

  return (
    <AuthLayout heroTitle={t("auth.welcomeBack")} heroSubtitle={t("auth.signInToContinue")}>
      <View style={[styles.fields, tightBlocked && styles.fieldsTight]}>
        {showSessionExpired ? (
          <EmptyState
            compact
            inline={inlineState}
            illustration="sessionExpired"
            title={t("auth.blockedStates.sessionExpired")}
            description={t("auth.blockedStates.sessionExpiredDescription")}
            style={styles.state}
          />
        ) : null}
        {/* The expired-session state already says to sign in again; one message is enough. */}
        {destinationNotice && !showSessionExpired ? (
          <FeedbackNotice variant="info" message={destinationNotice} />
        ) : null}
        <Controller
          control={control}
          name="email"
          render={({ field: { onChange, onBlur, value } }) => (
            <AuthTextField
              label={t("auth.emailOrUsername")}
              icon="mail"
              placeholder={t("auth.emailOrUsernamePlaceholder")}
              value={value}
              onChangeText={onChange}
              onBlur={onBlur}
              autoCapitalize="none"
              autoCorrect={false}
              keyboardType="email-address"
              textContentType="username"
              returnKeyType="next"
              submitBehavior="submit"
              onSubmitEditing={() => passwordRef.current?.focus()}
              error={localizeMessage(t, errors.email?.message)}
            />
          )}
        />

        <Controller
          control={control}
          name="password"
          render={({ field: { onChange, onBlur, value } }) => (
            <AuthTextField
              ref={passwordRef}
              label={t("auth.password")}
              icon="lock"
              placeholder="••••••••"
              value={value}
              onChangeText={onChange}
              onBlur={onBlur}
              secureTextEntry
              autoCapitalize="none"
              textContentType="password"
              returnKeyType="done"
              onSubmitEditing={onSubmit}
              error={localizeMessage(t, errors.password?.message)}
            />
          )}
        />

        <Pressable
          onPress={onForgotPassword}
          hitSlop={8}
          style={styles.forgotRow}
          accessibilityRole="button"
        >
          <Text style={styles.forgotText}>{t("auth.forgotPassword")}</Text>
        </Pressable>

        {blocked ? (
          <EmptyState
            compact
            inline={inlineState}
            illustration={blocked.illustration}
            title={t(blocked.title)}
            style={styles.state}
          />
        ) : null}
        {serverError ? (
          <FeedbackNotice variant="error" compact={tightBlocked} message={localizeMessage(t, serverError) ?? ""} />
        ) : null}

        <AuthButton
          onPress={onSubmit}
          loading={isSubmitting}
          disabled={isSubmitting || busyProvider !== null}
        >
          {t("auth.signIn")}
        </AuthButton>
      </View>

      <AuthSocialButtons
        isSubmitting={isSubmitting}
        busyProvider={busyProvider}
        onSocial={onSocial}
      />

      <View style={styles.footer}>
        <Text style={styles.footerText}>{t("auth.noAccount")} </Text>
        <Link href="/(auth)/register" replace>
          <Text style={styles.footerLink}>{t("auth.signUpFree")}</Text>
        </Link>
      </View>
    </AuthLayout>
  );
}

const styles = StyleSheet.create({
  state: { flex: 0, padding: 0 },
  fields: {
    gap: 17,
  },
  fieldsTight: {
    gap: 12,
  },
  forgotRow: {
    alignSelf: "flex-end",
    marginTop: -7,
  },
  forgotText: {
    color: authColors.ink,
    fontFamily: authFonts.medium,
    fontSize: fontSizes.xs,
    lineHeight: 18,
    textDecorationLine: "underline",
    letterSpacing: 0,
  },
  footer: {
    flexDirection: "row",
    justifyContent: "center",
    flexWrap: "wrap",
    marginTop: 28,
  },
  footerText: {
    color: authColors.muted,
    fontFamily: authFonts.regular,
    fontSize: fontSizes.xs,
    lineHeight: 19,
    letterSpacing: 0,
  },
  footerLink: {
    color: authColors.brand,
    fontFamily: authFonts.semibold,
    fontSize: fontSizes.xs,
    lineHeight: 19,
    letterSpacing: 0,
  },
});
