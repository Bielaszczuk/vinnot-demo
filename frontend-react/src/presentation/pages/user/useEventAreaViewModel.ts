import { useCallback, useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useCountryName } from '@hooks/useCountryName'
import { useToast } from '@hooks/useToast'
import { useRegions } from '@hooks/queries/wine/useRegions'
import { useEventArea, useUpdateEventArea, type EventAreaChange } from '@hooks/queries/notification/useEventArea'
import { isEventAreaChange, selectedRegionId } from '@domain/notification/eventArea'
import { filterByLabel } from '@shared/utils/labelSearch'
import { sortByLabel } from '@shared/utils/sortByLabel'
import type { SelectOption } from '@components/ui/Select'

/** The catalogue has thousands of regions: the picker shows at most this many matches of the typed text. */
const MAX_MATCHES = 50

export function useEventAreaViewModel() {
  const { t, i18n } = useTranslation()
  const language = i18n?.language
  const countryName = useCountryName()
  const { addToast } = useToast()
  const area = useEventArea()
  const regions = useRegions()
  const update = useUpdateEventArea()
  const current = area.data ?? null
  const [query, setQuery] = useState('')

  const apply = useCallback((change: EventAreaChange, success: string) => {
    update.mutate(change, {
      onSuccess: () => addToast({ type: 'success', message: t(success) }),
      onError: () => addToast({ type: 'error', message: t('notificationPreferences.eventArea.saveError') }),
    })
  }, [update, addToast, t])

  const selectRegion = useCallback((regionId: string) => {
    setQuery('')
    if (!isEventAreaChange(current, regionId)) return
    apply({ type: 'region', regionId }, 'notificationPreferences.eventArea.saved')
  }, [current, apply])

  const clear = useCallback(() => {
    if (!current) return
    apply({ type: 'clear' }, 'notificationPreferences.eventArea.cleared')
  }, [current, apply])

  // Every region with its country, in the reading order of the interface language.
  const options: SelectOption[] = useMemo(() => sortByLabel((regions.data ?? []).map((region) => ({
    value: region.id, label: `${region.name}, ${countryName(region.countryName)}`,
  })), language), [countryName, language, regions.data])
  const matches = useMemo(() => filterByLabel(options, query, MAX_MATCHES), [options, query])
  const regionId = selectedRegionId(current)

  return {
    t,
    isLoading: area.isLoading || regions.isLoading,
    error: area.error ?? regions.error ?? null,
    retry: () => {
      if (area.error) void area.refetch()
      if (regions.error) void regions.refetch()
    },
    isSaving: update.isPending,
    hasArea: current !== null,
    isApproximate: current?.kind === 'APPROXIMATE',
    selectedRegionId: regionId,
    selectedLabel: options.find((option) => option.value === regionId)?.label ?? null,
    query,
    setQuery,
    matches,
    selectRegion,
    clear,
  }
}
