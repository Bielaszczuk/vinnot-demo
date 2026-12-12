type Translate = (key: string, options?: Record<string, unknown>) => string;

/** A reservation hold in words ("1 day", "1 hour and 30 minutes") instead of raw minutes. */
export function formatHoldDuration(totalMinutes: number, t: Translate): string {
  const minutes = Math.max(0, Math.round(totalMinutes));
  const parts = [
    ["days", Math.floor(minutes / 1440)],
    ["hours", Math.floor((minutes % 1440) / 60)],
    ["minutes", minutes % 60],
  ] as const;
  const words = parts
    .filter(([, count]) => count > 0)
    .map(([unit, count]) => t(`duration.${unit}`, { count }));
  if (words.length === 0) return t("duration.minutes", { count: 0 });
  if (words.length === 1) return words[0]!;
  return `${words.slice(0, -1).join(", ")} ${t("duration.and")} ${words.at(-1)}`;
}
