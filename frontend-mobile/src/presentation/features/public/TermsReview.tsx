import { useState } from "react";
import { useTranslation } from "react-i18next";
import { Pressable, StyleSheet, Text, View } from "react-native";
import { Link } from "expo-router";
import { Check } from "lucide-react-native";
import type { useLegalAgreement } from "@/presentation/hooks/useLegalAgreement";
import { Button } from "@/presentation/components/ui/Button";
import { iconStrokes, lightTokens, radii } from "@/shared/theme/tokens";
import { textStyles, fontFamilies } from "@/shared/theme/typography";

export function TermsReview({ agreement, expanded = false }: {
  agreement: ReturnType<typeof useLegalAgreement>; expanded?: boolean;
}) {
  const [open, setOpen] = useState(expanded);
  const { t } = useTranslation();
  const { document, checked, setChecked, error, loading, retry, sending } = agreement;
  return <View style={styles.card}>
    {loading && <Text accessibilityLiveRegion="polite" style={styles.body}>{t("publicScreens.terms.loading")}</Text>}
    {error && <View style={styles.group}>
      <Text accessibilityRole="alert" style={styles.body}>{t("publicScreens.terms.loadFailed")}</Text>
      <Button onPress={retry}>{t("publicScreens.terms.reload")}</Button>
    </View>}
    {document && <>
      <Pressable accessibilityRole="button" accessibilityState={{ expanded: open }} onPress={() => setOpen(!open)} style={styles.disclosure}>
        <Text style={styles.title}>{document.title} · {document.version}</Text>
        <Text style={styles.link}>{open ? (t("publicScreens.terms.hideText")) : (t("publicScreens.terms.readFullText"))}</Text>
      </Pressable>
      {open && <View style={styles.group}>
        <Text style={styles.body}>{document.summary}</Text>
        {document.sections.map(section => <View key={section.id} style={styles.section}>
          <Text accessibilityRole="header" style={styles.title}>{section.title}</Text>
          <Text style={styles.body}>{section.body}</Text>
        </View>)}
      </View>}
      <Pressable accessibilityRole="checkbox" accessibilityState={{ checked, disabled: sending || error }} disabled={sending || error}
        onPress={() => setChecked(!checked)} style={styles.choice}>
        <View style={[styles.box, checked && styles.checked]}>{checked && <Check size={16} color={lightTokens.textInverted} strokeWidth={iconStrokes.heavy} />}</View>
        <Text style={[styles.body, { flex: 1 }]}>{t("publicScreens.terms.acceptVersion", { version: document.version })}</Text>
      </Pressable>
    </>}
    <Text style={styles.note}>{t("publicScreens.terms.privacyNote")}</Text>
    <Link href="/privacy" style={styles.link}>{t("publicScreens.terms.privacyPolicy")}</Link>
  </View>;
}
const styles = StyleSheet.create({
  card: { padding: 20, borderRadius: radii["2xl"], borderWidth: 1, borderColor: lightTokens.borderSoft, backgroundColor: lightTokens.surfaceDefault, gap: 18 },
  group: { gap: 20 },
  disclosure: { gap: 10, minHeight: 44 },
  section: { borderTopWidth: 1, borderTopColor: lightTokens.borderDefault, paddingTop: 18, gap: 10 },
  title: { ...textStyles.bodyMedium, color: lightTokens.textPrimary, fontFamily: fontFamilies.semibold },
  body: { ...textStyles.bodySmall, color: lightTokens.textSecondary, lineHeight: 24 },
  note: { ...textStyles.caption, color: lightTokens.textSecondary, lineHeight: 21 },
  link: { ...textStyles.bodySmall, color: lightTokens.brandPrimary, paddingVertical: 8 },
  choice: { flexDirection: "row", alignItems: "flex-start", gap: 12, borderTopWidth: 1, borderTopColor: lightTokens.borderDefault, paddingTop: 18, minHeight: 48 },
  box: { borderWidth: 1, borderColor: lightTokens.brandPrimary, borderRadius: radii.sm, width: 24, height: 24, alignItems: "center", justifyContent: "center" },
  checked: { backgroundColor: lightTokens.brandPrimary },
});
