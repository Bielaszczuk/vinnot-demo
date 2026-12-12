/**
 * Share of each grape of a catalog wine (#568): one whole-number percent per listed grape, blank when no source states
 * it. The rules (1..100, adding up to 100 at most) live in the admin wine draft; this field only collects the numbers.
 */
import { StyleSheet, Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import { TextField } from "@/presentation/components/ui/TextField";
import { lightTokens, spacing } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

export interface AdminGrapeSharesFieldProps {
  grapes: readonly string[];
  value: Readonly<Record<string, string>>;
  onChange: (percents: Record<string, string>) => void;
  error?: string;
  disabled?: boolean;
}

const onlyDigits = (text: string) => text.replace(/\D/g, "");

export function AdminGrapeSharesField({ grapes, value, onChange, error, disabled }: AdminGrapeSharesFieldProps) {
  const { t } = useTranslation();
  if (!grapes.length) return null;
  return (
    <View style={styles.field}>
      <View style={styles.grid}>
        {grapes.map((grape) => (
          <TextField
            key={grape}
            label={t("admin.wines.grapePercent", { name: grape })}
            value={value[grape] ?? ""}
            onChangeText={(text) => onChange({ ...value, [grape]: onlyDigits(text) })}
            keyboardType="number-pad"
            maxLength={3}
            placeholder="%"
            containerStyle={styles.share}
            editable={!disabled}
          />
        ))}
      </View>
      {error ? (
        <Text accessibilityRole="alert" accessibilityLiveRegion="polite" style={styles.error}>
          {error}
        </Text>
      ) : (
        <Text style={styles.hint}>{t("admin.wines.grapePercentsHint")}</Text>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  field: { gap: spacing[2] },
  grid: { flexDirection: "row", flexWrap: "wrap", gap: spacing[3] },
  share: { flexBasis: "45%", flexGrow: 1 },
  hint: { ...textStyles.caption, color: lightTokens.textTertiary, lineHeight: 17 },
  error: { ...textStyles.caption, color: lightTokens.danger, lineHeight: 17 },
});
