import { useState, type ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { ScrollView, StyleSheet, Text, View } from "react-native";
import { Link } from "expo-router";
import { useAuth } from "@/presentation/hooks/useAuth";
import { useSignOut } from "@/presentation/hooks/useSignOut";
import { useLegalAgreement } from "@/presentation/hooks/useLegalAgreement";
import { TermsReview } from "./TermsReview";
import { PublicHeader } from "./PublicHeader";
import { Button } from "@/presentation/components/ui/Button";
import { IllustratedState } from "@/presentation/components/ui/IllustratedState";
import { lightTokens, editorial } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

export function TermsGate({ children }: { children: ReactNode }) {
  const { t } = useTranslation();
  const { user, isAuthenticated, isInitializing } = useAuth();
  const { signOut: leave, signingOut } = useSignOut();
  const agreement = useLegalAgreement("account", user?.id, isAuthenticated && !isInitializing);
  const [exitFailed, setExitFailed] = useState(false);
  if (!isAuthenticated || isInitializing) return <>{children}</>;
  if (agreement.loading) return <View style={styles.waiting} accessibilityState={{ busy: true }}>
    <Text accessibilityLiveRegion="polite" style={styles.body}>{t("publicScreens.terms.checking")}</Text>
  </View>;
  if (!agreement.required && !agreement.error) return <>{children}</>;
  const requiresConsent = agreement.required && !!agreement.document;
  const signOut = <Button variant="ghost" disabled={agreement.sending} loading={signingOut} onPress={() => { void leave().catch(() => setExitFailed(true)); }}>{t("publicScreens.terms.signOut")}</Button>;
  const exitError = exitFailed && <Text accessibilityRole="alert" style={styles.body}>{t("publicScreens.terms.signOutFailed")}</Text>;
  // Without a connection the agreement cannot be checked; say so plainly instead of blaming the agreement.
  if (agreement.offline) return <View style={styles.screen}>
    <ScrollView contentContainerStyle={[styles.content, styles.centered]}>
      <IllustratedState kind="offline">
        <Button onPress={agreement.retry}>{t("publicScreens.terms.retry")}</Button>
        {signOut}
        {exitError}
      </IllustratedState>
    </ScrollView>
  </View>;
  return <View style={styles.screen}>
    {/* Back would only reopen this gate: accepting or signing out are the ways out. */}
    <PublicHeader title={t("publicScreens.terms.title")} showBack={false} />
    <ScrollView contentContainerStyle={styles.content}>
      <Text accessibilityRole="header" style={styles.title}>{requiresConsent
        ? (t("publicScreens.terms.beforeContinuing"))
        : (t("publicScreens.terms.verifyFailed"))}</Text>
      {requiresConsent && <Text style={styles.body}>{t("publicScreens.terms.reviewIntro")}</Text>}
      <TermsReview agreement={requiresConsent ? agreement : { ...agreement, document: undefined }} />
      {requiresConsent && <Button disabled={!agreement.selection || agreement.error} loading={agreement.sending} onPress={() => void agreement.accept()}>{t("publicScreens.terms.accept")}</Button>}
      {signOut}
      {exitError}
      <Link href="/legal" style={styles.link}>{t("publicScreens.terms.legalInformation")}</Link>
      <Link href="/contact" style={styles.link}>{t("publicScreens.terms.contactPrivacy")}</Link>
    </ScrollView>
  </View>;
}
const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: lightTokens.bgBase },
  waiting: { flex: 1, backgroundColor: lightTokens.bgBase, alignItems: "center", justifyContent: "center", padding: 20 },
  content: { padding: 20, paddingBottom: 50, gap: 22, maxWidth: 760, width: "100%", alignSelf: "center" },
  centered: { flexGrow: 1, justifyContent: "center" },
  title: { ...textStyles.headingLarge, color: lightTokens.textPrimary },
  body: { ...textStyles.bodyMedium, color: lightTokens.textSecondary },
  link: { ...textStyles.bodySmall, color: editorial.brand, paddingVertical: 10 },
});
