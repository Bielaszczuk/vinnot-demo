import { AdminFormDialog } from '@components/features/admin/AdminFormDialog'
import { catalogSuggestionProposal } from '@domain/admin/catalogSuggestion'
import type { AdminCatalogSuggestionsViewModel, CatalogChoice } from '../useAdminCatalogSuggestionsViewModel'

const SELECT = 'w-full rounded-lg border border-gray-200 px-3 py-2 text-sm'

interface CatalogChoiceDialogProps {
  vm: AdminCatalogSuggestionsViewModel
  choice: CatalogChoice
}

/** Picks the catalog region or country a suggestion is approved with when the proposed name has no single match. */
export function CatalogChoiceDialog({ vm, choice }: CatalogChoiceDialogProps) {
  const busy = vm.pendingId === choice.suggestion.id
  const fieldLabel = vm.t(`admin.catalogSuggestions.fields.${choice.kind}`)
  return (
    <AdminFormDialog open onClose={vm.cancelChoice} labelledBy="catalog-choice-title" widthClassName="max-w-md" panelClassName="p-6">
      <div className="space-y-4">
        <div>
          <h2 id="catalog-choice-title" className="text-lg font-semibold text-gray-900">{vm.t('admin.catalogSuggestions.choice.title')}</h2>
          <p className="mt-1 text-sm text-gray-600">
            {vm.t('admin.catalogSuggestions.choice.description', {
              value: catalogSuggestionProposal(choice.suggestion),
              wine: choice.suggestion.wineName,
            })}
          </p>
        </div>
        {choice.kind === 'REGION' && (
          <label className="block space-y-1 text-sm">
            <span className="text-gray-700">{vm.t('admin.catalogSuggestions.choice.country')}</span>
            <select
              aria-label={vm.t('admin.catalogSuggestions.choice.country')}
              value={choice.countryId}
              onChange={(event) => vm.setChoiceCountryId(event.target.value)}
              className={SELECT}
            >
              <option value="">{vm.t('admin.catalogSuggestions.choice.allCountries')}</option>
              {vm.countries.map((country) => <option key={country.id} value={country.id}>{country.name}</option>)}
            </select>
          </label>
        )}
        <label className="block space-y-1 text-sm">
          <span className="text-gray-700">{fieldLabel}</span>
          <select
            aria-label={fieldLabel}
            aria-invalid={choice.error ? true : undefined}
            value={choice.catalogId}
            onChange={(event) => vm.setChoiceCatalogId(event.target.value)}
            className={SELECT}
          >
            <option value="">{vm.t('admin.catalogSuggestions.choice.placeholder')}</option>
            {vm.choiceOptions.map((entry) => <option key={entry.id} value={entry.id}>{entry.name}</option>)}
          </select>
        </label>
        {choice.error && <p role="alert" className="text-sm text-red-700">{vm.t(choice.error)}</p>}
        <div className="flex justify-end gap-2">
          <button type="button" onClick={vm.cancelChoice} className="rounded-lg px-4 py-2 text-sm text-gray-600 hover:bg-gray-100">
            {vm.t('common.cancel')}
          </button>
          <button
            type="button"
            onClick={() => void vm.confirmChoice()}
            disabled={busy}
            className="rounded-lg bg-wine-700 px-4 py-2 text-sm font-medium text-white disabled:opacity-50"
          >
            {vm.t('admin.catalogSuggestions.approve')}
          </button>
        </div>
      </div>
    </AdminFormDialog>
  )
}
