/**
 * Catalog suggestions (#563, #568): grapes (each with its share when a source states it), a region, a country or the
 * vineyard altitude the AI proposes for a wine that lacks them, each backed by the web pages that verified it. They
 * wait for an administrator or moderator, who approves (the wine gets the value) or rejects them; the AI never writes
 * catalog fields directly. Pure rules: which suggestions need a catalog choice, what an approval sends, how a proposal
 * and its sources read and how each refusal code reads.
 */
import {
  formatGrapeComposition,
  formatVineyardAltitude,
  type AltitudeRange,
  type GrapeShare,
} from "@/domain/wine/grapeComposition";

export const CATALOG_SUGGESTION_FIELDS = ["GRAPES", "REGION", "COUNTRY", "ALTITUDE"] as const;
export type CatalogSuggestionField = (typeof CATALOG_SUGGESTION_FIELDS)[number];

export const CATALOG_SUGGESTION_CONFIDENCES = ["HIGH", "MEDIUM"] as const;
export type CatalogSuggestionConfidence = (typeof CATALOG_SUGGESTION_CONFIDENCES)[number];

export const CATALOG_SUGGESTION_STATUSES = ["PENDING", "APPROVED", "REJECTED"] as const;
export type CatalogSuggestionStatus = (typeof CATALOG_SUGGESTION_STATUSES)[number];

/** The catalog region or country a proposed name resolves to today. */
export interface CatalogSuggestionMatch {
  id: string;
  name: string;
}

/** A web page that mentions the wine and the proposed value; the backend fetched and checked it. */
export interface CatalogSuggestionSource {
  url: string;
  title: string | null;
}

export interface CatalogSuggestion {
  id: string;
  wineId: string;
  wineName: string;
  wineryName: string | null;
  field: CatalogSuggestionField;
  proposedValue: string;
  /** Grapes split into their names; a region or country is a single value. */
  proposedValues: string[];
  /** Grapes with their shares (GRAPES only); null when the backend sent none. */
  proposedComposition: GrapeShare[] | null;
  /** Vineyard altitude in meters (ALTITUDE only). */
  proposedAltitude: AltitudeRange | null;
  /** The verified pages behind the proposal. */
  sources: CatalogSuggestionSource[];
  confidence: CatalogSuggestionConfidence;
  status: CatalogSuggestionStatus;
  catalogMatch: CatalogSuggestionMatch | null;
  createdAt: string;
  reviewedAt: string | null;
}

export interface CatalogSuggestionPage {
  items: CatalogSuggestion[];
  totalItems: number;
}

/**
 * Only a region or a country is applied as a catalog entry; grapes take their catalog spelling on their own and an
 * altitude is a number.
 */
export function takesCatalogChoice(suggestion: Pick<CatalogSuggestion, "field">): boolean {
  return suggestion.field === "REGION" || suggestion.field === "COUNTRY";
}

/** A region or country whose name matches no single catalog entry can only be approved with an explicit choice. */
export function needsCatalogChoice(suggestion: Pick<CatalogSuggestion, "field" | "catalogMatch">): boolean {
  return takesCatalogChoice(suggestion) && !suggestion.catalogMatch;
}

export type CatalogSuggestionApproval =
  | { ok: true; catalogId: string | null }
  | { ok: false; error: "CHOICE_REQUIRED" };

/**
 * What an approval sends: the chosen catalog entry (it may override the match), none for grapes or an altitude, and a
 * refusal when a region or country without a match has no choice yet.
 */
export function toCatalogSuggestionApproval(
  suggestion: Pick<CatalogSuggestion, "field" | "catalogMatch">,
  choiceId: string | null,
): CatalogSuggestionApproval {
  if (!takesCatalogChoice(suggestion)) return { ok: true, catalogId: null };
  if (choiceId) return { ok: true, catalogId: choiceId };
  return needsCatalogChoice(suggestion) ? { ok: false, error: "CHOICE_REQUIRED" } : { ok: true, catalogId: null };
}

/** Refusal codes of the review endpoints and the message key of each one. */
export const CATALOG_SUGGESTION_ERROR_KEYS: Readonly<Record<string, string>> = {
  NOT_FOUND: "admin.catalogSuggestions.errors.notFound",
  CATALOG_SUGGESTION_ALREADY_REVIEWED: "admin.catalogSuggestions.errors.alreadyReviewed",
  CATALOG_SUGGESTION_OUTDATED: "admin.catalogSuggestions.errors.outdated",
  CATALOG_SUGGESTION_UNRESOLVED: "admin.catalogSuggestions.errors.unresolved",
  INVALID_CATALOG_SUGGESTION_CHOICE: "admin.catalogSuggestions.errors.invalidChoice",
};

export function catalogSuggestionErrorKey(code: string | undefined): string {
  return (code && CATALOG_SUGGESTION_ERROR_KEYS[code]) || "admin.catalogSuggestions.errors.generic";
}

/** After these refusals the suggestion is no longer pending (someone else decided it), so its row goes away. */
export function isSuggestionSettled(code: string | undefined): boolean {
  return code === "NOT_FOUND" || code === "CATALOG_SUGGESTION_ALREADY_REVIEWED";
}

/** The values to show: the grape names, or the single proposed region or country. */
export function proposedValuesOf(suggestion: Pick<CatalogSuggestion, "proposedValue" | "proposedValues">): string[] {
  return suggestion.proposedValues.length ? suggestion.proposedValues : [suggestion.proposedValue];
}

type ProposalParts = Pick<
  CatalogSuggestion,
  "field" | "proposedValue" | "proposedValues" | "proposedComposition" | "proposedAltitude"
>;

/**
 * How a proposal reads: grapes with their shares ("70% Merlot · 30% Pinot Noir"), an altitude as a range
 * ("1.100–1.300 m"), otherwise the proposed values, each through `showValue` (a country code becomes its name).
 */
export function proposalText(
  suggestion: ProposalParts,
  formatNumber: (value: number) => string,
  showValue: (value: string) => string = (value) => value,
): string {
  const altitude = suggestion.field === "ALTITUDE" ? suggestion.proposedAltitude : null;
  if (altitude) return formatVineyardAltitude(altitude.minMeters, altitude.maxMeters, formatNumber) ?? "";
  if (suggestion.field === "GRAPES" && suggestion.proposedComposition?.length)
    return formatGrapeComposition(suggestion.proposedComposition);
  return proposedValuesOf(suggestion).map(showValue).join(", ");
}

/** A source reads by its title, or by its site ("patagoniawines.com") when the page had none. */
export function sourceLabel(source: CatalogSuggestionSource): string {
  const title = source.title?.trim();
  if (title) return title;
  const host = /^[a-z][a-z0-9+.-]*:\/\/([^/?#:]+)/i.exec(source.url.trim())?.[1];
  return host ? host.replace(/^www\./i, "") : source.url;
}
