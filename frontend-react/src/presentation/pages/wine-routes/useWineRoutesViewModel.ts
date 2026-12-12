import { useMemo, useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import { useWineRoutes } from '@hooks/queries/wineRoute/useWineRoutes'
import { useCountries } from '@hooks/queries/wine/useCountries'
import { useRegions } from '@hooks/queries/wine/useRegions'
import { useUrlFilters } from '@hooks/useUrlFilters'
import { useUrlSearchInput } from '@hooks/useUrlSearchInput'
import { useReducedMotion } from '@hooks/useReducedMotion'
import { useCountryName } from '@hooks/useCountryName'
import { sortByLabel } from '@shared/utils/sortByLabel'
import type { RouteDifficulty, WineRoute, WineRouteFilter } from '@domain/route/route.types'

const DIFFICULTIES: readonly RouteDifficulty[] = ['short', 'medium', 'long']
const FILTER_KEYS = ['search', 'difficulty', 'country', 'region'] as const

function parseDifficulty(value: string): RouteDifficulty | null {
  return DIFFICULTIES.includes(value as RouteDifficulty) ? (value as RouteDifficulty) : null
}

/** Search, filters and page live in the URL and are applied by the API, so count and pages match the list. */
export function useWineRoutesViewModel() {
  const { t, i18n } = useTranslation()
  const language = i18n?.language
  const { values, page: currentPage, update } = useUrlFilters(FILTER_KEYS)
  const reducedMotion = useReducedMotion()
  const countryName = useCountryName()
  const urlSearch = values.search
  const selectedDifficulty = parseDifficulty(values.difficulty)
  const selectedCountry = values.country || null
  const selectedRegion = values.region || null

  // The box keeps what is typed and the URL follows it after a pause (see useUrlSearchInput).
  const writeSearch = useCallback((value: string) => update({ search: value }), [update])
  const { search, changeSearch } = useUrlSearchInput(urlSearch, writeSearch)
  const filter = useMemo<WineRouteFilter | undefined>(() => {
    const active: WineRouteFilter = {
      search: urlSearch.trim() || undefined,
      difficulty: selectedDifficulty ?? undefined,
      country: selectedCountry ?? undefined,
      region: selectedRegion ?? undefined,
    }
    return Object.values(active).some(Boolean) ? active : undefined
  }, [urlSearch, selectedCountry, selectedDifficulty, selectedRegion])
  const { data, isLoading, isError, error, refetch } = useWineRoutes(filter, currentPage, 20)
  const { data: countries = [] } = useCountries()
  const { data: regions = [] } = useRegions()

  const routes = useMemo<WineRoute[]>(() => data?.routes ?? [], [data?.routes])

  const pagination = data?.pagination
  const totalItems = pagination?.totalItems ?? 0
  const totalPages = pagination?.totalPages ?? 1
  const isFirstPage = currentPage === 0
  const isLastPage = currentPage >= totalPages - 1

  // The value stays the stored name the API filters by; the label follows the interface language and sets the order.
  const countryOptions = useMemo(
    () => sortByLabel(countries.map((country) => ({ value: country.name, label: countryName(country.name) })), language),
    [countries, countryName, language],
  )

  const regionOptions = useMemo(() => {
    if (!selectedCountry) return []
    const selectedCountryEntity = countries.find(
      (country) => country.name === selectedCountry || country.id === selectedCountry,
    )
    if (!selectedCountryEntity) return []
    return sortByLabel(
      regions
        .filter((region) => region.countryId === selectedCountryEntity.id)
        .map((region) => ({ value: region.name, label: region.name })),
      language,
    )
  }, [countries, language, regions, selectedCountry])

  const hasActiveFilters = !!(search || selectedDifficulty || selectedCountry || selectedRegion)

  const clearFilters = useCallback(() => {
    changeSearch('')
    update({ search: null, difficulty: null, country: null, region: null })
  }, [update, changeSearch])

  const handleDifficultyChange = useCallback((value: string) => {
    update({ difficulty: parseDifficulty(value) })
  }, [update])

  const handleCountryChange = useCallback((value: string) => {
    update({ country: value, region: null })
  }, [update])

  const handleRegionChange = useCallback((value: string) => {
    update({ region: value })
  }, [update])

  const goToPage = useCallback((page: number) => {
    update({ page })
    window.scrollTo({ top: 0, behavior: reducedMotion ? 'auto' : 'smooth' })
  }, [update, reducedMotion])

  return {
    t,
    search,
    selectedDifficulty,
    selectedCountry,
    selectedRegion,
    currentPage,
    routes,
    isLoading,
    isError,
    error,
    retry: refetch,
    totalItems,
    totalPages,
    isFirstPage,
    isLastPage,
    countryOptions,
    regionOptions,
    hasActiveFilters,
    clearFilters,
    handleSearchChange: changeSearch,
    handleDifficultyChange,
    handleCountryChange,
    handleRegionChange,
    goToPage,
  }
}
