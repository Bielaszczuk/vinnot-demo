/**
 * A slide's mini-chart as a preview (#556): dots or bars from one to five per row (a versus slide draws the second
 * side under the first) and a scale with each row's marker between its two ends.
 */
import { StyleSheet, Text, View } from "react-native";
import { CHART_VALUE_MAX, type MiniChart } from "@/domain/admin/socialSlideDesign";
import { lightTokens, radii, wine } from "@/shared/theme/tokens";
import { textStyles } from "@/shared/theme/typography";

const MARKS = Array.from({ length: CHART_VALUE_MAX }, (_, index) => index + 1);

function Marks({ kind, value, tone }: { kind: "DOTS" | "BARS"; value: number; tone: string }) {
  if (kind === "BARS") {
    return (
      <View style={styles.track}>
        <View style={[styles.bar, { width: `${(value / CHART_VALUE_MAX) * 100}%`, backgroundColor: tone }]} />
      </View>
    );
  }
  return (
    <View style={styles.dots}>
      {MARKS.map((mark) => (
        <View key={mark} style={[styles.dot, { borderColor: tone }, mark <= value && { backgroundColor: tone }]} />
      ))}
    </View>
  );
}

export function MiniChartView({ chart }: { chart: MiniChart }) {
  return (
    <View style={styles.chart} accessibilityRole="image">
      {chart.kind === "SCALE" ? (
        <>
          {chart.rows.map((row, index) => (
            <View key={index} style={styles.row}>
              <Text style={styles.label}>{row.label}</Text>
              <View style={styles.line}>
                <View
                  style={[styles.marker, { left: `${((row.value - 1) / (CHART_VALUE_MAX - 1)) * 100}%` }]}
                />
              </View>
            </View>
          ))}
          <View style={styles.ends}>
            <Text style={styles.end}>{chart.from}</Text>
            <Text style={styles.end}>{chart.to}</Text>
          </View>
        </>
      ) : (
        chart.rows.map((row, index) => (
          <View key={index} style={styles.row}>
            <Text style={styles.label}>{row.label}</Text>
            <Marks kind={chart.kind as "DOTS" | "BARS"} value={row.value} tone={wine[700]} />
            {row.versus !== null && <Marks kind={chart.kind as "DOTS" | "BARS"} value={row.versus} tone={wine[300]} />}
          </View>
        ))
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  chart: { gap: 6 },
  row: { gap: 3 },
  label: { ...textStyles.labelSmall, color: lightTokens.textSecondary },
  dots: { flexDirection: "row", gap: 4 },
  dot: { width: 10, height: 10, borderRadius: radii.full, borderWidth: 1 },
  track: { height: 8, borderRadius: radii.full, backgroundColor: lightTokens.bgMuted, overflow: "hidden" },
  bar: { height: 8, borderRadius: radii.full },
  line: { height: 2, backgroundColor: lightTokens.borderStrong, marginVertical: 5 },
  marker: { position: "absolute", top: -4, width: 10, height: 10, marginLeft: -5, borderRadius: radii.full,
    backgroundColor: wine[700] },
  ends: { flexDirection: "row", justifyContent: "space-between" },
  end: { ...textStyles.labelSmall, color: lightTokens.textTertiary },
});
