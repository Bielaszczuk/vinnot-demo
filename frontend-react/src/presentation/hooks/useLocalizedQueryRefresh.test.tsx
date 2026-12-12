import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, beforeEach, expect, it } from 'vitest'
import i18n from '@i18n/index'
import { queryKeys } from '@hooks/queries/queryKeys'
import { useLocalizedQueryRefresh } from './useLocalizedQueryRefresh'

let queryClient: QueryClient

function renderRefresh() {
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  return renderHook(useLocalizedQueryRefresh, { wrapper })
}

beforeEach(async () => {
  await i18n.changeLanguage('es-AR')
  queryClient = new QueryClient()
  queryClient.setQueryData(queryKeys.admin.wineSubmissions.list({ page: 0 }), { reason: 'Foto borrosa' })
  queryClient.setQueryData(queryKeys.admin.wineSubmissions.detail('s1'), { reason: 'Foto borrosa' })
  queryClient.setQueryData(queryKeys.wines.detail('w1'), { name: 'Malbec' })
})
afterEach(async () => {
  queryClient.clear()
  await i18n.changeLanguage('es-AR')
})

const stale = (queryKey: readonly unknown[]) => queryClient.getQueryState(queryKey)?.isInvalidated

it('leaves the cache alone while the language stays the same', () => {
  const view = renderRefresh()
  view.rerender()

  expect(stale(queryKeys.admin.wineSubmissions.list({ page: 0 }))).toBe(false)
})

it('refetches the wine submissions, whose reason labels the backend localizes, after a language switch', async () => {
  renderRefresh()
  await act(async () => { await i18n.changeLanguage('en-US') })

  expect(stale(queryKeys.admin.wineSubmissions.list({ page: 0 }))).toBe(true)
  expect(stale(queryKeys.admin.wineSubmissions.detail('s1'))).toBe(true)
  // Only queries with backend-localized text are refetched; the rest of the cache stays.
  expect(stale(queryKeys.wines.detail('w1'))).toBe(false)
})
