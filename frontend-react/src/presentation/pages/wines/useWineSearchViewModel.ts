import { useState, useCallback, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { useWineSearch } from '@hooks/queries/wine/useWineSearch'
import { useGrapeTypes } from '@hooks/queries/wine/useGrapeTypes'
import { useCountries } from '@hooks/queries/wine/useCountries'
import { useRegions } from '@hooks/queries/wine/useRegions'
import { useLocationCountry } from '@hooks/useLocationCountry'
import { useCountryName } from '@hooks/useCountryName'
import { useReducedMotion } from '@hooks/useReducedMotion'
import { useUrlFilters } from '@hooks/useUrlFilters'
import { useWineTypes } from '@hooks/queries/wine/useWineTypes'
import { wineTypeLabel } from '@shared/i18n/wineTypeLabel'
import { resolveStoredCountryName } from '@domain/location/countryNames'
import { SEARCH_MAX_LENGTH } from '@domain/search/searchLimits'
import { sortByLabel, sortTexts } from '@shared/utils/sortByLabel'
import type { WineFilter, WineType } from '@domain/wine/wine.types'

const PAGE_SIZE = 20
// `search` is the legacy spelling of `q`; it is read on arrival and dropped on the next search.
const FILTER_KEYS = ['q', 'search', 'type', 'grape', 'country', 'region'] as const
// `country=` (empty) means "all countries": the visitor turned the located country off.
const KEEP_EMPTY = ['country'] as const
const CATCH_ALL_LABELS = { BLEND: 'wines.grapeBlend', OTHER: 'wines.grapeOther' } as const

/**
 * Wine catalog state. Search text, type, grape, country, region and page live in
 * the URL, so Back, reloads and shared links restore the same results.
 */
export function useWineSearchViewModel() {
  const { t, i18n } = useTranslation()
  const { values, page, update, has } = useUrlFilters(FILTER_KEYS, { keepEmpty: KEEP_EMPTY })
  const reducedMotion = useReducedMotion()
  const countryName = useCountryName()

  const urlGrape = values.grape
  const [search, setSearch] = useState(() => (values.q || values.search).slice(0, SEARCH_MAX_LENGTH))
  const selectedType = values.type as WineType | ''
  const selectedRegion = values.region
  const { data: grapeTypes = [] } = useGrapeTypes()
  const { data: wineTypes = [] } = useWineTypes()
  const { data: countries = [], isPending: countriesPending } = useCountries()
  const { data: regions = [] } = useRegions()
  const countryChosen = has('country')
  const locationCountry = useLocationCountry(countries, !countryChosen)
  const storedCountryNames = useMemo(() => countries.map((country) => country.name), [countries])
  const effectiveCountry = countryChosen
    ? resolveStoredCountryName(values.country, storedCountryNames)
    : locationCountry.country
  // A linked country may be written in English ("Bhutan"): the catalog waits for the country list to resolve it to the
  // stored name, so the first request already carries the right filter.
  const resolvingCountry = countryChosen
    ? !!values.country && countriesPending
    : countriesPending || locationCountry.loading

  // A grape from a link (the home pills) matches the catalog ignoring case; an unknown one becomes search text.
  const selectedGrape = useMemo(() => {
    if (!urlGrape) return ''
    const match = grapeTypes.find((grape) => grape.name.toLowerCase() === urlGrape.toLowerCase())
    return match?.name ?? ''
  }, [grapeTypes, urlGrape])

  const effectiveSearch = useMemo(() => {
    if (search) return search
    return selectedGrape ? '' : urlGrape
  }, [search, urlGrape, selectedGrape])

  const filters = useMemo<Omit<WineFilter, 'search'>>(
    () => ({
      type: selectedType || undefined,
      grapeVariety: selectedGrape || undefined,
      country: effectiveCountry || undefined,
      region: selectedRegion || undefined,
    }),
    [selectedType, selectedGrape, effectiveCountry, selectedRegion],
  )

  const { data, isLoading, isError, error, refetch } = useWineSearch(effectiveSearch, filters, page, PAGE_SIZE, !resolvingCountry)

  const language = i18n?.language
  const english = language?.startsWith('en') === true

  // The value stays the stored name the API filters by; the label follows the interface language and sets the order.
  const countryOptions = useMemo(
    () => sortByLabel(countries.map((country) => ({ value: country.name, label: countryName(country.name) })), language),
    [countries, countryName, language],
  )

  const grapeOptions = useMemo(
    () => sortByLabel(grapeTypes.map((grape) => ({
      value: grape.name,
      label: grape.catchAll ? t(CATCH_ALL_LABELS[grape.catchAll]) : grape.name,
    })), language),
    [grapeTypes, language, t],
  )

  const regionOptions = useMemo(() => {
    if (!effectiveCountry) return []
    const selectedCountryEntity = countries.find(
      (country) => country.name === effectiveCountry || country.id === effectiveCountry,
    )
    if (!selectedCountryEntity) return []
    return sortTexts(
      regions.filter((region) => region.countryId === selectedCountryEntity.id).map((region) => region.name),
      language,
    )
  }, [countries, regions, effectiveCountry, language])

  const wines = data?.wines ?? []
  const pagination = data?.pagination
  // No figure while the country is located, the first page loads or the search failed: "0 wines" would be wrong.
  const catalogTotal = resolvingCountry || isError || !data ? null : data.total
  const totalPages = pagination?.totalPages ?? 1
  const hasActiveFilters = !!(
    effectiveSearch
    || selectedType
    || selectedGrape
    || effectiveCountry
    || selectedRegion
  )

  // Paging or searching pins the located country in the URL, so a shared link shows the same results.
  const pinnedCountry = useMemo(
    () => (countryChosen || !effectiveCountry ? {} : { country: effectiveCountry }),
    [countryChosen, effectiveCountry],
  )

  const handlePageChange = useCallback(
    (newPage: number) => {
      update({ ...pinnedCountry, page: newPage })
      window.scrollTo({ top: 0, behavior: reducedMotion ? 'auto' : 'smooth' })
    },
    [update, pinnedCountry, reducedMotion],
  )

  const clearFilters = useCallback(() => {
    setSearch('')
    update({ q: null, search: null, type: null, grape: null, country: '', region: null })
  }, [update])

  const handleSearchChange = useCallback(
    (value: string) => {
      const next = value.slice(0, SEARCH_MAX_LENGTH)
      setSearch(next)
      update({ ...pinnedCountry, q: next, search: null })
    },
    [update, pinnedCountry],
  )

  const handleTypeChange = useCallback((value: string) => update({ type: value }), [update])

  const handleGrapeChange = useCallback((value: string) => update({ grape: value }), [update])

  const handleCountryChange = useCallback((value: string) => update({ country: value, region: null }), [update])

  const handleRegionChange = useCallback((value: string) => update({ region: value }), [update])

  const typeOptions = wineTypes.map((item) => ({
    value: item.value,
    label: wineTypeLabel(t, item.value, english ? item.names.en : item.names.es),
  }))

  return {
    t,
    locationStatus: resolvingCountry ? 'locating' : effectiveCountry ? 'country' : 'global',
    search,
    searchMaxLength: SEARCH_MAX_LENGTH,
    searchAtLimit: search.length >= SEARCH_MAX_LENGTH,
    selectedType,
    selectedGrape,
    selectedCountry: effectiveCountry,
    selectedCountryLabel: countryName(effectiveCountry),
    selectedRegion,
    page,
    wines,
    isLoading: resolvingCountry || isLoading,
    isError,
    retry: refetch,
    error,
    pagination,
    catalogTotal,
    totalPages,
    hasActiveFilters,
    grapeOptions,
    countryOptions,
    regionOptions,
    typeOptions,
    handleSearchChange,
    handleTypeChange,
    handleGrapeChange,
    handleCountryChange,
    handleRegionChange,
    handlePageChange,
    clearFilters,
  }
}
