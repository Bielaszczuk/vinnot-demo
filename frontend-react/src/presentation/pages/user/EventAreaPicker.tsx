import { Button } from '@components/ui/Button'
import { EntityPicker } from '@components/ui/EntityPicker'
import { QueryErrorState } from '@components/ui/QueryErrorState'
import { Spinner } from '@components/ui/Spinner'
import { useEventAreaViewModel } from './useEventAreaViewModel'

/**
 * Region picker for "events near you"; the web never asks for a location. The catalogue holds thousands of
 * regions, so it is searched as you type instead of listed in one select.
 */
export function EventAreaPicker() {
  const vm = useEventAreaViewModel()
  const { t } = vm

  return (
    <div className="rounded-lg bg-gray-50 px-4 py-3">
      <span className="block font-medium text-gray-900">{t('notificationPreferences.eventArea.title')}</span>
      <span className="block text-xs text-gray-500">{t('notificationPreferences.eventArea.helper')}</span>
      {vm.isLoading ? (
        <div className="flex justify-center py-3"><Spinner size="sm" /></div>
      ) : vm.error ? (
        <QueryErrorState error={vm.error} onRetry={vm.retry} />
      ) : (
        <>
          {vm.isApproximate && (
            <span className="mt-2 block text-xs font-medium text-wine-700">{t('notificationPreferences.eventArea.approximate')}</span>
          )}
          <div className="mt-3 flex flex-col gap-2 sm:flex-row sm:items-start">
            <div className="flex-1">
              <EntityPicker
                id="event-area-region"
                label={t('notificationPreferences.eventArea.region')}
                hideLabel
                placeholder={t('notificationPreferences.eventArea.placeholder')}
                query={vm.query}
                onQueryChange={vm.setQuery}
                options={vm.matches}
                getOptionKey={(option) => option.value}
                getOptionLabel={(option) => option.label}
                onSelect={(option) => vm.selectRegion(option.value)}
                emptyLabel={(query) => t('notificationPreferences.eventArea.noMatch', { query })}
                selectedLabel={vm.selectedLabel}
                disabled={vm.isSaving}
              />
            </div>
            {vm.hasArea && (
              <Button variant="outline" size="sm" disabled={vm.isSaving} onClick={vm.clear}>
                {t('notificationPreferences.eventArea.clear')}
              </Button>
            )}
          </div>
        </>
      )}
    </div>
  )
}
