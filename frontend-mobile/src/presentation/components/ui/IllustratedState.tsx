import { illustrations } from "@/shared/illustrations";
import type { ReactNode } from "react";
import { StyleSheet, Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import { illustratedStateCopyKeys, illustrationForState, type IllustratedStateKind } from "@/presentation/feedback/illustratedState";
import { ImageWithFallback } from "./ImageWithFallback";
import { lightTokens } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

export function IllustratedState({
  kind,
  children,
  compact = false,
}: {
  kind: IllustratedStateKind;
  children?: ReactNode;
  compact?: boolean;
}) {
  const { t } = useTranslation();
  const copy = illustratedStateCopyKeys(kind);
  return (
    <View style={styles.container}>
      {/* Decorative: the heading and description below carry the meaning. */}
      <View
        style={styles.art}
        accessible={false}
        accessibilityElementsHidden
        importantForAccessibility="no-hide-descendants"
      >
        <ImageWithFallback
          fallbackSource={illustrations[illustrationForState(kind)]}
          style={{ width: "100%", height: compact ? 150 : 240 }}
        />
      </View>
      <Text accessibilityRole="header" style={styles.title}>
        {t(copy.title)}
      </Text>
      <Text style={styles.description}>{t(copy.description)}</Text>
      {children && <View style={styles.actions}>{children}</View>}
    </View>
  );
}
const styles = StyleSheet.create({
  container: {
    width: "100%",
    maxWidth: 640,
    alignSelf: "center",
    padding: 24,
    gap: 16,
    alignItems: "center",
  },
  art: { width: "100%" },
  title: { ...textStyles.headingSmall, textAlign: "center", color: lightTokens.textPrimary },
  description: { ...textStyles.bodyMedium, textAlign: "center", color: lightTokens.textSecondary },
  actions: { width: "100%", maxWidth: 360, gap: 12, marginTop: 8 },
});
