/**
 * AI catalog suggestions (#563, #568): grapes (with their percents when a source states them), a region, a country or
 * the vineyard altitude the AI proposes for a wine that lacks them. Every suggestion carries the web pages that
 * verified it. They stay pending until an administrator or moderator approves them (the catalog changes) or rejects
 * them; the AI never writes catalog fields directly.
 */

import { formatAltitudeRange, type AltitudeRange } from '@domain/wine/wine.altitude'
import { grapeShareLabel, mapGrapeCompositionFromRaw, type GrapeShare } from '@domain/wine/wine.grapeComposition'

export const CATALOG_SUGGESTION_FIELDS = ['GRAPES', 'REGION', 'COUNTRY', 'ALTITUDE'] as const
export type CatalogSuggestionField = (typeof CATALOG_SUGGESTION_FIELDS)[number]

export const CATALOG_SUGGESTION_CONFIDENCES = ['HIGH', 'MEDIUM'] as const
export type CatalogSuggestionConfidence = (typeof CATALOG_SUGGESTION_CONFIDENCES)[number]

/** Refusals of the review API the page can explain; `NOT_FOUND` stands for any 404. */
export const CATALOG_SUGGESTION_REFUSALS = [
  'CATALOG_SUGGESTION_ALREADY_REVIEWED',
  'CATALOG_SUGGESTION_OUTDATED',
  'CATALOG_SUGGESTION_UNRESOLVED',
  'INVALID_CATALOG_SUGGESTION_CHOICE',
  'NOT_FOUND',
] as const
export type CatalogSuggestionRefusal = (typeof CATALOG_SUGGESTION_REFUSALS)[number]

/** The catalog list a region or country suggestion is resolved against. */
export type CatalogChoiceKind = 'REGION' | 'COUNTRY'

export interface CatalogEntry {
  id: string
  name: string
}

/** A web page the backend fetched and found to state the wine and the proposed value. */
export interface CatalogSuggestionSource {
  url: string
  title: string | null
}

export interface CatalogSuggestion {
  id: string
  wineId: string
  wineName: string
  wineryName: string | null
  field: CatalogSuggestionField
  /** The single proposed name (the first grape for GRAPES). */
  proposedValue: string
  /** Every proposed grape for GRAPES; the proposed name otherwise. */
  proposedValues: string[]
  confidence: CatalogSuggestionConfidence
  /** The one catalog region or country the proposed name matches today; null when none or several match. */
  catalogMatch: CatalogEntry | null
  createdAt: string
  /** Every proposed grape with its percent (GRAPES); null when the suggestion has no composition. */
  proposedComposition: GrapeShare[] | null
  /** The proposed vineyard altitude (ALTITUDE). */
  proposedAltitude: AltitudeRange | null
  /** The verified sources, web pages only. */
  sources: CatalogSuggestionSource[]
}

/** What a suggestion looks like on the wire; enum values are plain strings until checked. */
export interface CatalogSuggestionRaw {
  id: string
  wineId: string
  wineName: string
  wineryName?: string | null
  field: string
  proposedValue: string
  proposedValues?: string[] | null
  confidence: string
  catalogMatch?: CatalogEntry | null
  createdAt: string
  proposedComposition?: unknown
  proposedAltitude?: { minMeters: number; maxMeters: number } | null
  sources?: Array<{ url: string; title?: string | null }> | null
}

/** The approval to send: `catalogId` names the chosen catalog entry, or is null to keep the match (or for grapes and altitudes). */
export interface CatalogSuggestionApproval {
  catalogId: string | null
}

function oneOf<T extends string>(values: readonly T[], value: string): T | null {
  return values.find((candidate) => candidate === value) ?? null
}

function webUrl(url: string): URL | null {
  try {
    const parsed = new URL(url)
    return parsed.protocol === 'https:' || parsed.protocol === 'http:' ? parsed : null
  } catch {
    return null
  }
}

/** Only http(s) pages are kept, so a source link can never run a script; a blank title reads as none. */
function mapSources(raw: CatalogSuggestionRaw['sources']): CatalogSuggestionSource[] {
  return (raw ?? []).flatMap((source) => (webUrl(source.url)
    ? [{ url: source.url, title: source.title?.trim() || null }]
    : []))
}

/** Suggestions with a field or confidence this build does not know are left out instead of guessed at. */
export function mapCatalogSuggestionFromRaw(raw: CatalogSuggestionRaw): CatalogSuggestion | null {
  const field = oneOf(CATALOG_SUGGESTION_FIELDS, raw.field)
  const confidence = oneOf(CATALOG_SUGGESTION_CONFIDENCES, raw.confidence)
  if (!field || !confidence) return null
  return {
    id: raw.id,
    wineId: raw.wineId,
    wineName: raw.wineName,
    wineryName: raw.wineryName ?? null,
    field,
    proposedValue: raw.proposedValue,
    proposedValues: raw.proposedValues ?? [],
    confidence,
    catalogMatch: raw.catalogMatch ?? null,
    createdAt: raw.createdAt,
    proposedComposition: mapGrapeCompositionFromRaw(raw.proposedComposition),
    proposedAltitude: raw.proposedAltitude
      ? { minMeters: raw.proposedAltitude.minMeters, maxMeters: raw.proposedAltitude.maxMeters }
      : null,
    sources: mapSources(raw.sources),
  }
}

/**
 * The proposal as reviewers read it: every grape (with its percent when known), the altitude range in the reader's
 * language, or the proposed region or country.
 */
export function catalogSuggestionProposal(suggestion: CatalogSuggestion, locale = 'es-AR'): string {
  if (suggestion.field === 'ALTITUDE' && suggestion.proposedAltitude) {
    return formatAltitudeRange(suggestion.proposedAltitude, locale)
  }
  if (suggestion.proposedComposition) return suggestion.proposedComposition.map(grapeShareLabel).join(', ')
  return suggestion.proposedValues.length > 0 ? suggestion.proposedValues.join(', ') : suggestion.proposedValue
}

/** A source by its page title, else by its site without the leading "www.". */
export function catalogSuggestionSourceLabel(source: CatalogSuggestionSource): string {
  return source.title ?? webUrl(source.url)?.hostname.replace(/^www\./, '') ?? source.url
}

/** Regions and countries resolve to a catalog entry; grapes and altitudes are applied as proposed. */
export function catalogChoiceKind(suggestion: CatalogSuggestion): CatalogChoiceKind | null {
  return suggestion.field === 'REGION' || suggestion.field === 'COUNTRY' ? suggestion.field : null
}

/** A region or country with no catalog match can only be approved with an explicit catalog choice. */
export function requiresCatalogChoice(suggestion: CatalogSuggestion): boolean {
  return catalogChoiceKind(suggestion) !== null && suggestion.catalogMatch === null
}

/**
 * The approval for a suggestion and an optional chosen catalog entry, or null when the suggestion needs a choice that
 * is missing. A choice is never sent for grapes or altitudes.
 */
export function catalogSuggestionApproval(
  suggestion: CatalogSuggestion,
  chosenCatalogId: string | null,
): CatalogSuggestionApproval | null {
  if (catalogChoiceKind(suggestion) === null) return { catalogId: null }
  if (chosenCatalogId) return { catalogId: chosenCatalogId }
  return requiresCatalogChoice(suggestion) ? null : { catalogId: null }
}
