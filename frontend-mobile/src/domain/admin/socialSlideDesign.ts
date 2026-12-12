/**
 * The design of a content slide (#556), mirroring the backend `PostCopy.Slide`, `SlideLayout`, `SpotKey` and
 * `MiniChart`: `SPOT` a spot illustration with a headline and a caption strip, `CHART` the same with a mini-chart,
 * `VERSUS` two things side by side. The design is optional and all or nothing: a slide stored before it existed has
 * no layout and keeps the plain title and body card.
 */

export const SLIDE_LAYOUTS = ["SPOT", "CHART", "VERSUS"] as const;
export type SlideLayout = (typeof SLIDE_LAYOUTS)[number];

/** The closed catalog of spot illustrations; the code names the art file. @contract backend SpotKey. */
export const SPOT_KEYS = [
  "soil-limestone",
  "soil-clay",
  "soil-granite",
  "soil-slate",
  "sun-climate",
  "relief-altitude",
  "rain",
  "barrel",
  "steel-tank",
  "map-vineyard",
  "vine-spring",
  "vine-summer",
  "vine-autumn",
  "vine-winter",
  "thermometer",
  "grape-malbec",
  "grape-cabernet-sauvignon",
  "grape-merlot",
  "grape-syrah",
  "grape-tempranillo",
  "grape-pinot-noir",
  "grape-chardonnay",
  "grape-sauvignon-blanc",
  "grape-torrontes",
  "glass-white",
  "glass-rose",
  "glass-red",
  "glass-orange",
  "aroma-red-fruit",
  "aroma-black-fruit",
  "aroma-citrus",
  "aroma-floral",
  "aroma-spice",
  "aroma-wood",
  "food-cheese",
  "food-red-meat",
  "food-poultry",
  "food-fish",
  "food-vegetables",
  "food-dessert",
] as const;
export type SpotKey = (typeof SPOT_KEYS)[number];

/** `DOTS` and `BARS` draw one to five marks per row; `SCALE` places markers on one line from `from` to `to`. */
export const CHART_KINDS = ["DOTS", "BARS", "SCALE"] as const;
export type ChartKind = (typeof CHART_KINDS)[number];

export const CHART_ROWS_MIN = 1;
export const CHART_ROWS_MAX = 5;
export const CHART_LABEL_MAX = 24;
export const CHART_VALUE_MIN = 1;
export const CHART_VALUE_MAX = 5;
/** The value a new row starts with: the middle of the scale. */
export const CHART_DEFAULT_VALUE = 3;

export interface MiniChartRow {
  label: string;
  value: number;
  /** The second side's value on a `VERSUS` slide; null otherwise. */
  versus: number | null;
}

export interface MiniChart {
  kind: ChartKind;
  /** Ends of a scale (required there, optional otherwise), up to 24 characters. */
  from: string | null;
  to: string | null;
  rows: MiniChartRow[];
}

export interface SlideDesign {
  layout: SlideLayout | null;
  spot: SpotKey | null;
  /** The second side's spot; only on `VERSUS`. */
  versusSpot: SpotKey | null;
  chart: MiniChart | null;
}

export const NO_SLIDE_DESIGN: SlideDesign = { layout: null, spot: null, versusSpot: null, chart: null };

export type SlideDesignError =
  | "SLIDE_CHART_REQUIRED"
  | "SLIDE_CHART_ROWS"
  | "SLIDE_CHART_SCALE_ENDS"
  | "SLIDE_CHART_LABEL"
  | "SLIDE_CHART_VALUE"
  | "SLIDE_CHART_VERSUS"
  | "SLIDE_VERSUS_SPOTS";

export interface RawSlideDesign {
  layout?: string | null;
  spot?: string | null;
  versusSpot?: string | null;
  chart?: {
    kind?: string | null;
    from?: string | null;
    to?: string | null;
    rows?: { label?: string | null; value?: number | null; versus?: number | null }[] | null;
  } | null;
}

function pick<T extends string>(values: readonly T[], raw: string | null | undefined, normalize: (value: string) => string) {
  if (!raw) return null;
  const wanted = normalize(raw.trim());
  return values.find((value) => value === wanted) ?? null;
}

const upper = (value: string) => value.toUpperCase();
const lower = (value: string) => value.toLowerCase();
const textOrNull = (value: string | null | undefined) => (value?.trim() ? value.trim() : null);

export function isSpotKey(value: unknown): value is SpotKey {
  return typeof value === "string" && (SPOT_KEYS as readonly string[]).includes(value);
}

/**
 * The design the API sent, read the way the backend reads it (case and spaces ignored). A slide without a layout is
 * plain; a spot this build does not know is dropped, so the slide keeps its layout and shows no illustration.
 */
export function parseSlideDesign(raw: RawSlideDesign): SlideDesign {
  const layout = pick(SLIDE_LAYOUTS, raw.layout, upper);
  if (!layout) return NO_SLIDE_DESIGN;
  const kind = pick(CHART_KINDS, raw.chart?.kind, upper);
  return {
    layout,
    spot: pick(SPOT_KEYS, raw.spot, lower),
    versusSpot: layout === "VERSUS" ? pick(SPOT_KEYS, raw.versusSpot, lower) : null,
    chart:
      raw.chart && kind
        ? {
            kind,
            from: textOrNull(raw.chart.from),
            to: textOrNull(raw.chart.to),
            rows: (raw.chart.rows ?? []).map((row) => ({
              label: row.label ?? "",
              value: row.value ?? CHART_DEFAULT_VALUE,
              versus: row.versus ?? null,
            })),
          }
        : null,
  };
}

function emptyChart(): MiniChart {
  return { kind: "DOTS", from: null, to: null, rows: [{ label: "", value: CHART_DEFAULT_VALUE, versus: null }] };
}

/** Whether every row carries the second side (a versus chart) or none does. */
const compares = (chart: MiniChart) => chart.rows.every((row) => row.versus !== null);

/**
 * Moves a slide to another layout, keeping what the new one accepts: no layout clears the design; `SPOT` has no
 * chart; `CHART` keeps (or starts) a single-sided chart; `VERSUS` keeps only a chart that already compares.
 */
export function withLayout(design: SlideDesign, layout: SlideLayout | null): SlideDesign {
  if (!layout) return NO_SLIDE_DESIGN;
  if (layout === "SPOT") return { layout, spot: design.spot, versusSpot: null, chart: null };
  if (layout === "CHART") {
    const chart = design.chart
      ? { ...design.chart, rows: design.chart.rows.map((row) => ({ ...row, versus: null })) }
      : emptyChart();
    return { layout, spot: design.spot, versusSpot: null, chart };
  }
  const chart = design.chart && design.chart.kind !== "SCALE" && compares(design.chart) ? design.chart : null;
  return { layout, spot: design.spot, versusSpot: design.versusSpot, chart };
}

/** What the backend would refuse in a design (400 `INVALID_POST_COPY`); empty when it is valid. */
export function slideDesignErrors(design: SlideDesign): SlideDesignError[] {
  const { layout } = design;
  if (!layout || layout === "SPOT") return [];
  // A versus slide draws both sides: without them the renderer would fall back to a plain vignette.
  const spotsMissing = layout === "VERSUS" && (!design.spot || !design.versusSpot);
  return [...chartErrors(design), ...(spotsMissing ? (["SLIDE_VERSUS_SPOTS"] as const) : [])];
}

function chartErrors(design: SlideDesign): SlideDesignError[] {
  const { layout, chart } = design;
  if (!chart) return layout === "CHART" ? ["SLIDE_CHART_REQUIRED"] : [];
  const errors: SlideDesignError[] = [];
  if (chart.rows.length < CHART_ROWS_MIN || chart.rows.length > CHART_ROWS_MAX) errors.push("SLIDE_CHART_ROWS");
  const tooLong = (value: string | null) => (value?.trim().length ?? 0) > CHART_LABEL_MAX;
  if (chart.kind === "SCALE" && (!chart.from?.trim() || !chart.to?.trim())) errors.push("SLIDE_CHART_SCALE_ENDS");
  if (tooLong(chart.from) || tooLong(chart.to) || chart.rows.some((row) => !row.label.trim() || tooLong(row.label)))
    errors.push("SLIDE_CHART_LABEL");
  const outOfRange = (value: number | null) =>
    value !== null && !(Number.isInteger(value) && value >= CHART_VALUE_MIN && value <= CHART_VALUE_MAX);
  if (chart.rows.some((row) => outOfRange(row.value) || outOfRange(row.versus))) errors.push("SLIDE_CHART_VALUE");
  const versusRows = chart.rows.filter((row) => row.versus !== null).length;
  if (layout === "CHART" && versusRows > 0) errors.push("SLIDE_CHART_VERSUS");
  if (layout === "VERSUS" && (chart.kind === "SCALE" || versusRows !== chart.rows.length)) errors.push("SLIDE_CHART_VERSUS");
  return errors;
}

/** The design an edit sends: labels and scale ends trimmed, an empty end left out. */
export function toSlideDesignPayload(design: SlideDesign): SlideDesign {
  if (!design.layout) return NO_SLIDE_DESIGN;
  const { chart } = design;
  return {
    layout: design.layout,
    spot: design.spot,
    versusSpot: design.layout === "VERSUS" ? design.versusSpot : null,
    chart: chart
      ? {
          kind: chart.kind,
          from: textOrNull(chart.from),
          to: textOrNull(chart.to),
          rows: chart.rows.map((row) => ({ label: row.label.trim(), value: row.value, versus: row.versus })),
        }
      : null,
  };
}
