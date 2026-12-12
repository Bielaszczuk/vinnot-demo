/**
 * Edits the design of one content slide (#556): the layout (plain, spot, chart or versus), the spot illustration
 * (and the second side's on a versus slide) and the mini-chart: its kind, the scale ends and one to five rows with a
 * label and a value from 1 to 5 (plus the second side's value on a versus slide).
 */
import { Pressable, StyleSheet, Text, View } from "react-native";
import { useTranslation } from "react-i18next";
import { Minus, Plus } from "lucide-react-native";
import { ChoiceChips } from "@/presentation/components/forms";
import { Button } from "@/presentation/components/ui/Button";
import { TextField } from "@/presentation/components/ui/TextField";
import {
  CHART_DEFAULT_VALUE,
  CHART_KINDS,
  CHART_LABEL_MAX,
  CHART_ROWS_MAX,
  CHART_ROWS_MIN,
  CHART_VALUE_MAX,
  CHART_VALUE_MIN,
  SLIDE_LAYOUTS,
  SPOT_KEYS,
  type ChartKind,
  type MiniChart,
  type MiniChartRow,
  type SlideDesign,
  type SlideLayout,
  type SpotKey,
} from "@/domain/admin/socialSlideDesign";
import { lightTokens, radii, wine } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";
import { NotificationOptionPicker } from "../notifications/NotificationOptionPicker";
import { socialPostStyles } from "./socialPostStyles";

const PLAIN = "PLAIN" as const;
type LayoutChoice = SlideLayout | typeof PLAIN;

function ValueStepper({
  label,
  value,
  disabled,
  onChange,
}: {
  label: string;
  value: number;
  disabled: boolean;
  onChange: (value: number) => void;
}) {
  const { t } = useTranslation();
  return (
    <View style={styles.stepper} accessibilityRole="adjustable" accessibilityLabel={label} accessibilityValue={{
      min: CHART_VALUE_MIN, max: CHART_VALUE_MAX, now: value }}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t("admin.socialPosts.chart.decrease", { label })}
        disabled={disabled || value <= CHART_VALUE_MIN}
        onPress={() => onChange(value - 1)}
        style={styles.step}
      >
        <Minus size={16} color={wine[700]} />
      </Pressable>
      <Text style={styles.stepValue}>{value}</Text>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t("admin.socialPosts.chart.increase", { label })}
        disabled={disabled || value >= CHART_VALUE_MAX}
        onPress={() => onChange(value + 1)}
        style={styles.step}
      >
        <Plus size={16} color={wine[700]} />
      </Pressable>
    </View>
  );
}

export function SlideDesignEditor({
  design,
  slideNumber,
  disabled,
  onLayoutChange,
  onChange,
}: {
  design: SlideDesign;
  slideNumber: number;
  disabled: boolean;
  onLayoutChange: (layout: SlideLayout | null) => void;
  onChange: (change: (design: SlideDesign) => SlideDesign) => void;
}) {
  const { t } = useTranslation();
  const spotOptions = SPOT_KEYS.map((code) => ({ id: code, name: t(`admin.socialPosts.spots.${code}`) }));
  const versus = design.layout === "VERSUS";
  const chart = design.chart;

  const setChart = (update: (chart: MiniChart) => MiniChart | null) =>
    onChange((current) => ({ ...current, chart: current.chart ? update(current.chart) : null }));
  const setRow = (index: number, row: Partial<MiniChartRow>) =>
    setChart((current) => ({
      ...current,
      rows: current.rows.map((candidate, position) => (position === index ? { ...candidate, ...row } : candidate)),
    }));
  const newRow = (): MiniChartRow => ({
    label: "",
    value: CHART_DEFAULT_VALUE,
    versus: versus ? CHART_DEFAULT_VALUE : null,
  });
  // A new chart starts with one row in the middle of the scale (both sides on a versus slide).
  const startChart = () =>
    onChange((current) => ({ ...current, chart: { kind: "DOTS", from: null, to: null, rows: [newRow()] } }));

  return (
    <View style={styles.editor}>
      <ChoiceChips<LayoutChoice>
        label={t("admin.socialPosts.editor.layout", { index: slideNumber })}
        options={([PLAIN, ...SLIDE_LAYOUTS] as LayoutChoice[]).map((value) => ({
          value,
          label: t(value === PLAIN ? "admin.socialPosts.layouts.PLAIN" : `admin.socialPosts.layouts.${value}`),
        }))}
        value={design.layout ?? PLAIN}
        onChange={(value) => onLayoutChange(value === PLAIN ? null : value)}
        disabled={disabled}
      />
      {design.layout && (
        <NotificationOptionPicker
          label={t(versus ? "admin.socialPosts.editor.spotFirst" : "admin.socialPosts.editor.spot")}
          value={design.spot}
          options={spotOptions}
          allLabel={t("admin.socialPosts.editor.noSpot")}
          disabled={disabled}
          onSelect={(spot) => onChange((current) => ({ ...current, spot: spot as SpotKey | null }))}
        />
      )}
      {versus && (
        <NotificationOptionPicker
          label={t("admin.socialPosts.editor.spotSecond")}
          value={design.versusSpot}
          options={spotOptions}
          allLabel={t("admin.socialPosts.editor.noSpot")}
          disabled={disabled}
          onSelect={(spot) => onChange((current) => ({ ...current, versusSpot: spot as SpotKey | null }))}
        />
      )}
      {design.layout && design.layout !== "SPOT" && (
        <View style={styles.chart}>
          <Text style={socialPostStyles.label}>{t("admin.socialPosts.editor.chart")}</Text>
          {!chart ? (
            <Button size="sm" variant="outline" disabled={disabled} onPress={startChart}>
              {t("admin.socialPosts.editor.addChart")}
            </Button>
          ) : (
            <>
              <ChoiceChips<ChartKind>
                label={t("admin.socialPosts.editor.chartKind")}
                options={CHART_KINDS.filter((kind) => !versus || kind !== "SCALE").map((value) => ({
                  value,
                  label: t(`admin.socialPosts.chartKinds.${value}`),
                }))}
                value={chart.kind}
                onChange={(kind) => setChart((current) => ({ ...current, kind }))}
                disabled={disabled}
              />
              {chart.kind === "SCALE" && (
                <View style={styles.ends}>
                  <TextField
                    label={t("admin.socialPosts.editor.scaleFrom")}
                    value={chart.from ?? ""}
                    maxLength={CHART_LABEL_MAX}
                    editable={!disabled}
                    onChangeText={(from) => setChart((current) => ({ ...current, from }))}
                    containerStyle={styles.end}
                  />
                  <TextField
                    label={t("admin.socialPosts.editor.scaleTo")}
                    value={chart.to ?? ""}
                    maxLength={CHART_LABEL_MAX}
                    editable={!disabled}
                    onChangeText={(to) => setChart((current) => ({ ...current, to }))}
                    containerStyle={styles.end}
                  />
                </View>
              )}
              {chart.rows.map((row, index) => {
                const rowLabel = row.label.trim() || t("admin.socialPosts.editor.chartRow", { index: index + 1 });
                return (
                  <View key={index} style={styles.row}>
                    <TextField
                      label={t("admin.socialPosts.editor.chartRow", { index: index + 1 })}
                      value={row.label}
                      maxLength={CHART_LABEL_MAX}
                      editable={!disabled}
                      onChangeText={(label) => setRow(index, { label })}
                    />
                    <ValueStepper
                      label={versus ? t("admin.socialPosts.editor.firstSide", { label: rowLabel }) : rowLabel}
                      value={row.value}
                      disabled={disabled}
                      onChange={(value) => setRow(index, { value })}
                    />
                    {versus && (
                      <ValueStepper
                        label={t("admin.socialPosts.editor.secondSide", { label: rowLabel })}
                        value={row.versus ?? CHART_DEFAULT_VALUE}
                        disabled={disabled}
                        onChange={(value) => setRow(index, { versus: value })}
                      />
                    )}
                    {chart.rows.length > CHART_ROWS_MIN && (
                      <Button
                        size="sm"
                        variant="ghost"
                        disabled={disabled}
                        onPress={() =>
                          setChart((current) => ({
                            ...current,
                            rows: current.rows.filter((_, position) => position !== index),
                          }))
                        }
                      >
                        {t("admin.socialPosts.editor.removeChartRow", { index: index + 1 })}
                      </Button>
                    )}
                  </View>
                );
              })}
              {chart.rows.length < CHART_ROWS_MAX && (
                <Button
                  size="sm"
                  variant="outline"
                  disabled={disabled}
                  onPress={() => setChart((current) => ({ ...current, rows: [...current.rows, newRow()] }))}
                >
                  {t("admin.socialPosts.editor.addChartRow")}
                </Button>
              )}
              {versus && (
                <Button size="sm" variant="ghost" disabled={disabled} onPress={() => setChart(() => null)}>
                  {t("admin.socialPosts.editor.removeChart")}
                </Button>
              )}
            </>
          )}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  editor: { gap: 10 },
  chart: { gap: 8 },
  ends: { flexDirection: "row", gap: 8 },
  end: { flex: 1 },
  row: {
    gap: 6,
    borderRadius: radii.md,
    backgroundColor: lightTokens.bgSubtle,
    padding: 8,
  },
  stepper: { flexDirection: "row", alignItems: "center", gap: 12 },
  step: {
    minWidth: 44,
    minHeight: 44,
    borderRadius: radii.full,
    borderWidth: 1,
    borderColor: lightTokens.borderDefault,
    alignItems: "center",
    justifyContent: "center",
  },
  stepValue: { ...textStyles.titleSmall, color: lightTokens.textPrimary, minWidth: 16, textAlign: "center" },
});
