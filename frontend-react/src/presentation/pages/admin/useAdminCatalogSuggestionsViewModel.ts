import { useCallback, useMemo, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import {
  catalogChoiceKind,
  catalogSuggestionApproval,
  type CatalogChoiceKind,
  type CatalogEntry,
  type CatalogSuggestion,
} from '@domain/admin/catalogSuggestion'
import { catalogSuggestionRefusal } from '@services/adminCatalogSuggestions.service'
import { useToast } from '@hooks/useToast'
import { useCountries } from '@hooks/queries/wine/useCountries'
import { useRegions } from '@hooks/queries/wine/useRegions'
import {
  useAdminCatalogSuggestions,
  useDecideAdminCatalogSuggestion,
} from '@hooks/queries/admin/useAdminCatalogSuggestions'

const PAGE_SIZE = 20
const ERRORS = 'admin.catalogSuggestions.errors'

const withId = (ids: ReadonlySet<string>, id: string): ReadonlySet<string> => new Set(ids).add(id)

/** The catalog entry a reviewer is picking to approve a region or country suggestion. */
export interface CatalogChoice {
  suggestion: CatalogSuggestion
  kind: CatalogChoiceKind
  /** Narrows the region list; empty means every country. */
  countryId: string
  catalogId: string
  /** Translation key of the problem with the current choice. */
  error: string | null
}

export function useAdminCatalogSuggestionsViewModel() {
  const { t } = useTranslation()
  const { addToast } = useToast()
  const [page, setPage] = useState(0)
  const [decidedIds, setDecidedIds] = useState<ReadonlySet<string>>(() => new Set())
  const [outdatedIds, setOutdatedIds] = useState<ReadonlySet<string>>(() => new Set())
  const [pendingId, setPendingId] = useState<string | null>(null)
  const [choice, setChoice] = useState<CatalogChoice | null>(null)
  const deciding = useRef(false)
  const listQuery = useAdminCatalogSuggestions(page, PAGE_SIZE)
  const decideMutation = useDecideAdminCatalogSuggestion()
  const countryData = useCountries().data
  const regionData = useRegions().data
  const countries = useMemo(() => countryData ?? [], [countryData])
  const regions = useMemo(() => regionData ?? [], [regionData])

  const totalItems = listQuery.data?.totalItems ?? 0
  const totalPages = Math.ceil(totalItems / PAGE_SIZE)
  // Rows decided here leave at once; the refetch after the decision confirms it.
  const suggestions = (listQuery.data?.items ?? []).filter((suggestion) => !decidedIds.has(suggestion.id))

  /** A decided row leaves the list; deciding the last row of a later page goes back one page. */
  const removeRow = useCallback((id: string) => {
    setDecidedIds((current) => withId(current, id))
    if (page > 0 && suggestions.length === 1 && suggestions[0]?.id === id) setPage(page - 1)
  }, [page, suggestions])

  const openChoice = useCallback((suggestion: CatalogSuggestion, error: string | null = null) => {
    const kind = catalogChoiceKind(suggestion)
    if (kind) setChoice({ suggestion, kind, countryId: '', catalogId: '', error })
  }, [])

  const decide = useCallback(async (
    suggestion: CatalogSuggestion,
    decision: 'APPROVE' | 'REJECT',
    catalogId: string | null,
  ) => {
    if (deciding.current) return
    deciding.current = true
    setPendingId(suggestion.id)
    try {
      await decideMutation.mutateAsync({ id: suggestion.id, decision, catalogId })
      removeRow(suggestion.id)
      setChoice(null)
      addToast({ type: 'success', message: t(decision === 'APPROVE' ? 'admin.catalogSuggestions.approved' : 'admin.catalogSuggestions.rejected') })
    } catch (error) {
      const refusal = catalogSuggestionRefusal(error)
      const message = `${ERRORS}.${refusal ?? 'generic'}`
      addToast({ type: 'error', message: t(message) })
      if (refusal === 'CATALOG_SUGGESTION_ALREADY_REVIEWED' || refusal === 'NOT_FOUND') {
        removeRow(suggestion.id)
        setChoice(null)
      } else if (refusal === 'CATALOG_SUGGESTION_OUTDATED') {
        setOutdatedIds((current) => withId(current, suggestion.id))
        setChoice(null)
      } else if (refusal === 'CATALOG_SUGGESTION_UNRESOLVED') {
        openChoice(suggestion)
      } else if (refusal === 'INVALID_CATALOG_SUGGESTION_CHOICE') {
        setChoice((current) => (current ? { ...current, error: message } : current))
      }
    } finally {
      deciding.current = false
      setPendingId(null)
    }
  }, [addToast, decideMutation, openChoice, removeRow, t])

  const approve = useCallback(async (suggestion: CatalogSuggestion) => {
    const approval = catalogSuggestionApproval(suggestion, null)
    if (approval) await decide(suggestion, 'APPROVE', approval.catalogId)
    else openChoice(suggestion)
  }, [decide, openChoice])

  const reject = useCallback((suggestion: CatalogSuggestion) => decide(suggestion, 'REJECT', null), [decide])

  /** Inside the picker an explicit entry is always required, also when the backend could not resolve a match. */
  const confirmChoice = useCallback(async () => {
    if (!choice) return
    if (!choice.catalogId) {
      setChoice({ ...choice, error: 'admin.catalogSuggestions.choice.required' })
      return
    }
    await decide(choice.suggestion, 'APPROVE', choice.catalogId)
  }, [choice, decide])

  const choiceOptions = useMemo<CatalogEntry[]>(() => {
    if (!choice) return []
    if (choice.kind === 'COUNTRY') return countries.map(({ id, name }) => ({ id, name }))
    return regions
      .filter((region) => !choice.countryId || region.countryId === choice.countryId)
      .map(({ id, name }) => ({ id, name }))
  }, [choice, countries, regions])

  return {
    t,
    page,
    setPage,
    suggestions,
    totalItems,
    totalPages,
    isLoading: listQuery.isLoading,
    isError: listQuery.isError,
    refetch: listQuery.refetch,
    approve,
    reject,
    isDeciding: decideMutation.isPending,
    pendingId,
    isOutdated: (id: string) => outdatedIds.has(id),
    choice,
    countries,
    choiceOptions,
    setChoiceCountryId: (countryId: string) =>
      setChoice((current) => (current ? { ...current, countryId, catalogId: '', error: null } : current)),
    setChoiceCatalogId: (catalogId: string) =>
      setChoice((current) => (current ? { ...current, catalogId, error: null } : current)),
    confirmChoice,
    cancelChoice: () => setChoice(null),
  }
}

export type AdminCatalogSuggestionsViewModel = ReturnType<typeof useAdminCatalogSuggestionsViewModel>
