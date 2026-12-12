import { useSupportReference } from "@/presentation/hooks/useSupportReference";
import { useAuth } from "@/presentation/hooks/useAuth";
import { PublicHero } from "./PublicHero";
import { StyleSheet, Text, View, Pressable } from "react-native";
import { Link } from "expo-router";
import { useTranslation } from "react-i18next";
import { useSupportForm } from "@/presentation/hooks/useSupportForm";
import { PublicHeader } from "./PublicHeader";
import { TextField } from "@/presentation/components/ui/TextField";
import { KeyboardAwareScrollView } from "@/presentation/components/ui/KeyboardAwareScrollView";
import { Button } from "@/presentation/components/ui/Button";
import { EmptyState } from "@/presentation/components/ui/Feedback";
import { illustrationForState, resolveIllustratedState } from "@/presentation/feedback/illustratedState";
import { lightTokens, editorial, radii } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";
import { publicContact } from "@/domain/public/public-content";

export function ContactScreen() {
  const { user } = useAuth();
  return (
    <ContactForm
      key={user?.id ?? "guest"}
      identity={user ? { email: user.email, name: user.name } : undefined}
    />
  );
}
function ContactForm({ identity }: { identity?: { email: string; name: string } }) {
  const { t, i18n } = useTranslation();
  const { form, setForm, sending, receipt, error, failure, fieldErrors, retryBlocked, submit } = useSupportForm(
    identity,
    i18n.language.startsWith("en") ? "en" : "es",
  );
  const { reference, copy, copyState } = useSupportReference(receipt);
  const topics = ["support", "privacy", "report", "appeal", "partnership", "general"] as const;
  return (
    <View style={styles.screen}>
      <PublicHeader title={t("publicScreens.contact.title")} />
      <KeyboardAwareScrollView keyboardShouldPersistTaps="handled" contentContainerStyle={styles.content}>
        <PublicHero
          image="winery"
          eyebrow={t("publicScreens.contact.eyebrow")}
          title={t("publicScreens.contact.heroTitle")}
          summary={
            t("publicScreens.contact.summary")
          }
        />
        <Text style={styles.body}>
          {t("publicScreens.contact.intro")}
        </Text>
        <Link href="/help" style={styles.link}>
          {t("publicScreens.contact.faq")}
        </Link>
        <Link href={`mailto:${publicContact.email}`} style={styles.link}>
          {publicContact.email}
        </Link>
        <TextField
          label={t("publicScreens.contact.name")}
          value={form.name}
          maxLength={100}
          editable={!sending}
          error={fieldErrors.includes("name") ? t("publicScreens.contact.errors.name") : undefined}
          onChangeText={(name) => setForm((current) => ({ ...current, name }))}
        />
        <TextField
          label={t("publicScreens.contact.email")}
          value={form.email}
          maxLength={254}
          autoCapitalize="none"
          keyboardType="email-address"
          autoCorrect={false}
          spellCheck={false}
          editable={!sending && !identity}
          error={fieldErrors.includes("email") ? t("publicScreens.contact.errors.email") : undefined}
          onChangeText={(email) => setForm((current) => ({ ...current, email }))}
        />
        {identity && (
          <Text style={styles.body}>
            {t("publicScreens.contact.accountEmail")}
          </Text>
        )}
        <View style={styles.rule} />
        <Text style={styles.label}>{t("publicScreens.contact.topic")}</Text>
        <View style={styles.topics}>
          {topics.map((subject) => (
            <Pressable
              key={subject}
              accessibilityRole="radio"
              accessibilityState={{ checked: form.subject === subject, disabled: sending }}
              disabled={sending}
              onPress={() => setForm((current) => ({ ...current, subject }))}
              style={[styles.topic, form.subject === subject && styles.selected]}
            >
              <Text style={styles.link}>{t(`publicScreens.contact.topics.${subject}`)}</Text>
            </Pressable>
          ))}
        </View>
        <TextField
          label={t("publicScreens.contact.message")}
          multiline
          numberOfLines={6}
          style={{ minHeight: 144, textAlignVertical: "top" }}
          maxLength={4000}
          value={form.message}
          editable={!sending}
          error={fieldErrors.includes("message") ? t("publicScreens.contact.errors.message") : undefined}
          onChangeText={(message) => setForm((current) => ({ ...current, message }))}
        />
        <Text style={styles.body}>
          {t("publicScreens.contact.dataUse")}
        </Text>
        <Link href="/privacy" style={styles.link}>
          {t("publicScreens.contact.privacyPolicy")}
        </Link>
        {error === "failed" && (
          <EmptyState
            compact
            illustration={illustrationForState(resolveIllustratedState(failure))}
            title={t("publicScreens.contact.failedTitle")}
            style={styles.state}
          />
        )}
        {error && (
          <Text accessibilityRole="alert" style={styles.notice}>
            {error === "invalid"
              ? t("publicScreens.contact.invalid")
              : t("publicScreens.contact.failed")}
          </Text>
        )}
        {retryBlocked && (
          <Text accessibilityLiveRegion="polite" style={styles.notice}>
            {t("publicScreens.contact.retryBlocked")}
          </Text>
        )}
        {receipt && (
          <View style={styles.notice}>
            <Text accessibilityLiveRegion="polite" style={styles.body}>
              {t("publicScreens.contact.received")}
            </Text>
            <Text selectable style={styles.reference}>
              {reference}
            </Text>
            <Button variant="ghost" onPress={() => void copy()}>
              {copyState === "copied"
                ? t("publicScreens.contact.copied")
                : t("publicScreens.contact.copyReference")}
            </Button>
            {copyState === "failed" && (
              <Text accessibilityRole="alert" style={styles.body}>
                {t("publicScreens.contact.copyFailed")}
              </Text>
            )}
          </View>
        )}
        <Button disabled={retryBlocked} loading={sending} onPress={() => void submit()}>
          {t("publicScreens.contact.send")}
        </Button>
      </KeyboardAwareScrollView>
    </View>
  );
}
const styles = StyleSheet.create({
  state: { flex: 0, padding: 0 },
  rule: { height: 1, backgroundColor: lightTokens.borderDefault, marginVertical: 6 },
  screen: { flex: 1, backgroundColor: lightTokens.bgBase },
  content: {
    padding: 24,
    paddingBottom: 48,
    gap: 20,
    maxWidth: 700,
    width: "100%",
    alignSelf: "center",
  },
  title: { ...textStyles.headingLarge, color: lightTokens.textPrimary },
  body: { ...textStyles.bodyMedium, color: lightTokens.textSecondary },
  label: { ...textStyles.bodySmall, color: lightTokens.textPrimary },
  link: { ...textStyles.bodySmall, color: editorial.brand },
  topics: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  topic: {
    borderWidth: 1,
    borderColor: lightTokens.borderDefault,
    borderRadius: radii["2xl"],
    paddingHorizontal: 16,
    paddingVertical: 12,
  },
  selected: { backgroundColor: lightTokens.brandTint, borderColor: lightTokens.brandPrimary },
  reference: { ...textStyles.labelMedium, color: editorial.brand, marginVertical: 12 },
  notice: {
    ...textStyles.bodySmall,
    color: editorial.brand,
    backgroundColor: lightTokens.bgMuted,
    padding: 16,
    borderRadius: radii.xl,
  },
});
