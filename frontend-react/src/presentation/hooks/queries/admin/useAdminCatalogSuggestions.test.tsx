import { createElement, type PropsWithChildren } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { adminCatalogSuggestionsService } from '@services/adminCatalogSuggestions.service'
import { queryKeys } from '../queryKeys'
import { useAdminCatalogSuggestions, useDecideAdminCatalogSuggestion } from './useAdminCatalogSuggestions'

afterEach(() => vi.restoreAllMocks())

function setup() {
  const cache = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = ({ children }: PropsWithChildren) => createElement(QueryClientProvider, { client: cache }, children)
  return { cache, wrapper }
}

it('reads one page of pending suggestions', async () => {
  const { cache, wrapper } = setup()
  vi.spyOn(adminCatalogSuggestionsService, 'listPending').mockResolvedValue({ items: [], totalItems: 0 })
  const { result } = renderHook(() => useAdminCatalogSuggestions(2, 20), { wrapper })
  await waitFor(() => expect(result.current.isSuccess).toBe(true))
  expect(adminCatalogSuggestionsService.listPending).toHaveBeenCalledWith(2, 20)
  cache.clear()
})

it('approves or rejects and refreshes the queue and the wines only after a decision succeeds', async () => {
  const { cache, wrapper } = setup()
  cache.setQueryData(queryKeys.admin.catalogSuggestions.list({ page: 0, size: 20 }), { items: [], totalItems: 0 })
  cache.setQueryData(queryKeys.wines.all, [])
  const approve = vi.spyOn(adminCatalogSuggestionsService, 'approve')
    .mockRejectedValueOnce(new Error('offline'))
    .mockResolvedValueOnce(undefined)
  const reject = vi.spyOn(adminCatalogSuggestionsService, 'reject').mockResolvedValue(undefined)
  const { result } = renderHook(() => useDecideAdminCatalogSuggestion(), { wrapper })

  await act(async () => {
    await expect(result.current.mutateAsync({ id: 's-1', decision: 'APPROVE', catalogId: 'r-1' })).rejects.toThrow('offline')
  })
  expect(cache.getQueryState(queryKeys.admin.catalogSuggestions.list({ page: 0, size: 20 }))?.isInvalidated).toBe(false)

  await act(async () => { await result.current.mutateAsync({ id: 's-1', decision: 'APPROVE', catalogId: 'r-1' }) })
  await act(async () => { await result.current.mutateAsync({ id: 's-2', decision: 'REJECT', catalogId: null }) })
  expect(approve).toHaveBeenLastCalledWith('s-1', 'r-1')
  expect(reject).toHaveBeenCalledWith('s-2')
  expect(cache.getQueryState(queryKeys.admin.catalogSuggestions.list({ page: 0, size: 20 }))?.isInvalidated).toBe(true)
  expect(cache.getQueryState(queryKeys.wines.all)?.isInvalidated).toBe(true)
  cache.clear()
})
