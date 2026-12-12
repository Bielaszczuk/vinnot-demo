import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { AdminBackLink } from '@components/features/admin/AdminBackLink'
import { AdminPageHeader } from '@components/features/admin/AdminPageHeader'
import { AdminPagination } from '@components/features/admin/AdminPagination'
import { AdminQueryError } from '@components/features/admin/AdminQueryError'
import { EmptyState } from '@components/ui/EmptyState'
import { Spinner } from '@components/ui/Spinner'
import {
  catalogChoiceKind,
  catalogSuggestionProposal,
  catalogSuggestionSourceLabel,
} from '@domain/admin/catalogSuggestion'
import { formatShortDate } from '@shared/utils/date'
import { useAdminCatalogSuggestionsViewModel } from './useAdminCatalogSuggestionsViewModel'
import { CatalogChoiceDialog } from './catalog-suggestions/CatalogChoiceDialog'

/**
 * Review queue of the grapes, regions, countries and vineyard altitudes the AI proposes for wines that lack them
 * (#563, #568), each with the web pages that verified it.
 */
export function AdminCatalogSuggestionsPage() {
  const { i18n } = useTranslation()
  const vm = useAdminCatalogSuggestionsViewModel()
  const locale = i18n.resolvedLanguage ?? i18n.language
  return (
    <div className="space-y-6">
      <AdminBackLink />
      <AdminPageHeader
        title={vm.t('admin.catalogSuggestions.title')}
        subtitle={vm.t('admin.catalogSuggestions.subtitle')}
      />

      <div className="overflow-hidden rounded-xl border border-gray-200 bg-white shadow-sm">
        {vm.isError ? <AdminQueryError retry={vm.refetch} /> : vm.isLoading ? <div className="p-12 text-center"><Spinner /></div> : vm.suggestions.length === 0 ? (
          <EmptyState compact illustration="noWines" title={vm.t('admin.catalogSuggestions.empty')} />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead><tr className="border-b border-gray-100 text-left text-xs uppercase text-gray-500">
                <th className="px-5 py-3">{vm.t('admin.catalogSuggestions.columns.wine')}</th>
                <th className="px-5 py-3">{vm.t('admin.catalogSuggestions.columns.field')}</th>
                <th className="px-5 py-3">{vm.t('admin.catalogSuggestions.columns.proposal')}</th>
                <th className="px-5 py-3">{vm.t('admin.catalogSuggestions.columns.confidence')}</th>
                <th className="px-5 py-3">{vm.t('admin.catalogSuggestions.columns.createdAt')}</th>
                <th className="px-5 py-3 text-right">{vm.t('admin.common.actions')}</th>
              </tr></thead>
              <tbody className="divide-y divide-gray-100">
                {vm.suggestions.map((suggestion) => {
                  const outdated = vm.isOutdated(suggestion.id)
                  const busy = vm.pendingId === suggestion.id
                  const resolvesToCatalog = catalogChoiceKind(suggestion) !== null
                  return (
                    <tr key={suggestion.id} className="align-top hover:bg-wine-50/40">
                      <td className="px-5 py-3">
                        <Link to={`/wines/${suggestion.wineId}`} className="font-medium text-gray-900 hover:text-wine-700 hover:underline">{suggestion.wineName}</Link>
                        {suggestion.wineryName && <p className="text-gray-500">{suggestion.wineryName}</p>}
                      </td>
                      <td className="px-5 py-3 text-gray-600">{vm.t(`admin.catalogSuggestions.fields.${suggestion.field}`)}</td>
                      <td className="px-5 py-3">
                        <p className="break-words text-gray-900">{catalogSuggestionProposal(suggestion, locale)}</p>
                        {resolvesToCatalog && (suggestion.catalogMatch ? (
                          <span className="mt-1 inline-block rounded-full bg-green-100 px-2 py-0.5 text-xs text-green-800">
                            {vm.t('admin.catalogSuggestions.matched', { name: suggestion.catalogMatch.name })}
                          </span>
                        ) : (
                          <span className="mt-1 inline-block rounded-full bg-amber-100 px-2 py-0.5 text-xs text-amber-800">
                            {vm.t('admin.catalogSuggestions.unmatched')}
                          </span>
                        ))}
                        {suggestion.sources.length > 0 && (
                          <div className="mt-2">
                            <p className="text-xs text-gray-500">{vm.t('admin.catalogSuggestions.sources')}</p>
                            <ul className="mt-0.5 space-y-0.5">
                              {suggestion.sources.map((source) => (
                                <li key={source.url} className="max-w-xs truncate text-xs">
                                  <a href={source.url} target="_blank" rel="noopener noreferrer" className="text-wine-700 hover:underline">
                                    {catalogSuggestionSourceLabel(source)}
                                  </a>
                                </li>
                              ))}
                            </ul>
                          </div>
                        )}
                      </td>
                      <td className="px-5 py-3">
                        <span className="rounded-full bg-wine-50 px-2.5 py-1 text-xs text-wine-800">{vm.t(`admin.catalogSuggestions.confidence.${suggestion.confidence}`)}</span>
                      </td>
                      <td className="px-5 py-3 text-gray-500">{formatShortDate(suggestion.createdAt, locale)}</td>
                      <td className="px-5 py-3 text-right">
                        <div className="flex justify-end gap-2">
                          {!outdated && (
                            <button
                              type="button"
                              onClick={() => void vm.approve(suggestion)}
                              disabled={busy}
                              className="rounded-lg bg-wine-700 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-50"
                            >
                              {vm.t('admin.catalogSuggestions.approve')}
                            </button>
                          )}
                          <button
                            type="button"
                            onClick={() => void vm.reject(suggestion)}
                            disabled={busy}
                            className="rounded-lg border border-gray-200 px-3 py-1.5 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50"
                          >
                            {vm.t('admin.catalogSuggestions.reject')}
                          </button>
                        </div>
                        {outdated && <p className="mt-2 max-w-xs text-left text-xs text-amber-800 sm:ml-auto">{vm.t('admin.catalogSuggestions.outdatedNotice')}</p>}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
        <AdminPagination page={vm.page} totalPages={vm.totalPages} totalItems={vm.totalItems} onPageChange={vm.setPage} label={vm.t('admin.catalogSuggestions.items')} />
      </div>

      {vm.choice && <CatalogChoiceDialog vm={vm} choice={vm.choice} />}
    </div>
  )
}
