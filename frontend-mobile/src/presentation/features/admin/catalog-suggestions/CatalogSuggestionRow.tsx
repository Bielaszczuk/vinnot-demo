/**
 * One pending catalog suggestion: the wine (opens it), what the AI proposes (grapes with their shares, or an altitude
 * range) and how sure it is, the verified pages behind it (each opens in the browser), the catalog entry it resolves
 * to, and the approve and reject actions.
 */
import { Pressable, StyleSheet, Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import { ChevronRight } from "lucide-react-native";
import {
  proposalText,
  sourceLabel,
  takesCatalogChoice,
  type CatalogSuggestion,
} from "@/domain/admin/catalogSuggestion";
import { Button } from "@/presentation/components/ui/Button";
import { useCountryName } from "@/presentation/hooks/useCountryName";
import { useFormatters } from "@/presentation/hooks/ui/useFormatters";
import { lightTokens, wine } from "@/shared/theme/tokens";
import { DetailField, adminCommunityStyles } from "../../community/AdminCommunityParts";

export interface CatalogSuggestionRowProps {
  suggestion: CatalogSuggestion;
  date: string;
  busy: boolean;
  /** Another decision is running: this row waits. */
  locked: boolean;
  outdated: boolean;
  onOpenWine: () => void;
  onOpenSource: (url: string) => void;
  onApprove: () => void;
  onReject: () => void;
}

export function CatalogSuggestionRow({
  suggestion,
  date,
  busy,
  locked,
  outdated,
  onOpenWine,
  onOpenSource,
  onApprove,
  onReject,
}: CatalogSuggestionRowProps) {
  const { t } = useTranslation();
  const countryName = useCountryName();
  const { formatNumber } = useFormatters();
  const show = (value: string) => (suggestion.field === "COUNTRY" ? countryName(value) : value);
  const match = suggestion.catalogMatch;
  return (
    <View style={styles.row}>
      <Pressable
        accessibilityRole="link"
        accessibilityLabel={`${t("admin.catalogSuggestions.openWine")}: ${suggestion.wineName}`}
        onPress={onOpenWine}
        style={styles.wine}
      >
        <View style={styles.wineText}>
          <Text style={adminCommunityStyles.rowTitle}>{suggestion.wineName}</Text>
          <Text style={adminCommunityStyles.help}>
            {suggestion.wineryName ?? t("admin.catalogSuggestions.noWinery")}
          </Text>
        </View>
        <ChevronRight size={19} color={wine[700]} />
      </Pressable>
      <DetailField label={t(`admin.catalogSuggestions.fields.${suggestion.field}`)}>
        {proposalText(suggestion, formatNumber, show)}
      </DetailField>
      {suggestion.sources.length > 0 && (
        <DetailField label={t("admin.catalogSuggestions.sources")}>
          <View style={styles.sources}>
            {suggestion.sources.map((source) => (
              <Text
                key={source.url}
                accessibilityRole="link"
                numberOfLines={1}
                style={styles.source}
                onPress={() => onOpenSource(source.url)}
              >
                {sourceLabel(source)}
              </Text>
            ))}
          </View>
        </DetailField>
      )}
      <Text style={adminCommunityStyles.help}>
        {`${t(`admin.catalogSuggestions.confidence.${suggestion.confidence}`)} · ${date}`}
      </Text>
      {takesCatalogChoice(suggestion) && (
        <Text style={adminCommunityStyles.help}>
          {match
            ? t("admin.catalogSuggestions.matched", { name: show(match.name) })
            : t("admin.catalogSuggestions.noMatch")}
        </Text>
      )}
      {outdated && <Text style={adminCommunityStyles.error}>{t("admin.catalogSuggestions.outdatedNotice")}</Text>}
      <View style={styles.actions}>
        <Button size="sm" variant="outline" onPress={onReject} disabled={busy || locked} style={styles.action}>
          {t("admin.catalogSuggestions.reject")}
        </Button>
        <Button
          size="sm"
          onPress={onApprove}
          disabled={busy || locked || outdated}
          loading={busy}
          style={styles.action}
        >
          {t(
            takesCatalogChoice(suggestion) && !match
              ? "admin.catalogSuggestions.chooseAndApprove"
              : "admin.catalogSuggestions.approve",
          )}
        </Button>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    gap: 10,
    padding: 16,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: lightTokens.borderDefault,
    backgroundColor: lightTokens.surfaceDefault,
  },
  wine: { flexDirection: "row", alignItems: "center", gap: 12, minHeight: 44 },
  wineText: { flex: 1, gap: 4 },
  sources: { gap: 2 },
  source: { ...adminCommunityStyles.preview, paddingVertical: 4, color: wine[700], textDecorationLine: "underline" },
  actions: { flexDirection: "row", gap: 10, marginTop: 4 },
  action: { flex: 1 },
});
