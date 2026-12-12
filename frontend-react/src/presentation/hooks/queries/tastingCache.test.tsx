import { createElement, type PropsWithChildren } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { winesService } from '@services/wines.service'
import { cellarService } from '@services/cellar.service'
import { queryKeys } from './queryKeys'
import { useCreateReview } from './wine/useCreateReview'
import { useUpdateReview } from './wine/useUpdateReview'
import { useDeleteReview } from './wine/useDeleteReview'
import { useCellarQuickAdd } from './wine/useCellarQuickAdd'
import { useUpdateCellarEntry } from './cellar/useUpdateCellarEntry'
import { useRemoveCellarEntry } from './cellar/useRemoveCellarEntry'

const auth = vi.hoisted(() => ({ user: { id: 'me' } as { id: string } | null }))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ user: auth.user }) }))

afterEach(() => {
  vi.restoreAllMocks()
  auth.user = { id: 'me' }
})

/** Every view that shows the member's own reviews or cellar, whichever of them changed. */
const dependent = [
  queryKeys.wines.search({ type: 'RED', page: 0 }),
  queryKeys.wines.list({ countryId: 'ar' }),
  queryKeys.cellar.list({}),
  queryKeys.social.profile('me'),
  queryKeys.social.reviews('me', 0),
  queryKeys.social.cellar('me', 0),
  queryKeys.users.myStats(),
  queryKeys.users.myPoints(),
  queryKeys.community.publications('me', 0),
  queryKeys.admin.reviews.list({}),
  queryKeys.admin.stats(),
]
const untouched = [
  queryKeys.wines.detail('other'),
  queryKeys.wines.comparison('a', 'b', 'es'),
  queryKeys.social.profile('someone-else'),
]

function setup() {
  const cache = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  for (const key of [queryKeys.wines.detail('wine'), ...dependent, ...untouched]) cache.setQueryData(key, 'cached')
  const wrapper = ({ children }: PropsWithChildren) => createElement(QueryClientProvider, { client: cache }, children)
  return { cache, wrapper }
}

const stale = (cache: QueryClient, key: readonly unknown[]) => cache.getQueryState(key)?.isInvalidated

const mutations: Array<{ name: string; touchesWine: boolean; run: (wrapper: (props: PropsWithChildren) => React.ReactElement) => Promise<void> }> = [
  {
    name: 'creating a review',
    touchesWine: true,
    run: async (wrapper) => {
      vi.spyOn(winesService, 'addReview').mockResolvedValue({} as never)
      const { result } = renderHook(() => useCreateReview(), { wrapper })
      await act(async () => { await result.current.mutateAsync({ wineId: 'wine', rating: 4 }) })
    },
  },
  {
    name: 'updating a review',
    touchesWine: true,
    run: async (wrapper) => {
      vi.spyOn(winesService, 'updateReview').mockResolvedValue({} as never)
      const { result } = renderHook(() => useUpdateReview(), { wrapper })
      await act(async () => { await result.current.mutateAsync({ wineId: 'wine', reviewId: 'review', rating: 4 }) })
    },
  },
  {
    name: 'deleting a review',
    touchesWine: true,
    run: async (wrapper) => {
      vi.spyOn(winesService, 'deleteReview').mockResolvedValue()
      const { result } = renderHook(() => useDeleteReview(), { wrapper })
      await act(async () => { await result.current.mutateAsync({ wineId: 'wine', reviewId: 'review' }) })
    },
  },
  {
    name: 'adding a wine to the cellar',
    touchesWine: true,
    run: async (wrapper) => {
      vi.spyOn(cellarService, 'quickAddWine').mockResolvedValue({} as never)
      const { result } = renderHook(() => useCellarQuickAdd(), { wrapper })
      await act(async () => {
        await result.current.mutateAsync({ wineId: 'wine', rating: 4, purchasePrice: null, notes: null })
      })
    },
  },
  {
    name: 'editing a cellar entry',
    touchesWine: false,
    run: async (wrapper) => {
      vi.spyOn(cellarService, 'updateWine').mockResolvedValue({} as never)
      const { result } = renderHook(() => useUpdateCellarEntry(), { wrapper })
      await act(async () => { await result.current.mutateAsync({ cellarWineId: 'entry', updates: { rating: 3 } }) })
    },
  },
  {
    name: 'removing a cellar entry',
    touchesWine: false,
    run: async (wrapper) => {
      vi.spyOn(cellarService, 'removeWine').mockResolvedValue()
      const { result } = renderHook(() => useRemoveCellarEntry(), { wrapper })
      await act(async () => { await result.current.mutateAsync('entry') })
    },
  },
]

describe('review and cellar changes refresh every view that depends on them', () => {
  it.each(mutations)('$name refreshes wine search, lists, the own profile, stats and moderation', async ({ run, touchesWine }) => {
    const { cache, wrapper } = setup()
    await run(wrapper)
    for (const key of dependent) expect(stale(cache, key), JSON.stringify(key)).toBe(true)
    expect(stale(cache, queryKeys.wines.detail('wine'))).toBe(touchesWine)
    for (const key of untouched) expect(stale(cache, key), JSON.stringify(key)).toBe(false)
    cache.clear()
  })

  it('still refreshes the shared views when nobody is signed in', async () => {
    auth.user = null
    const { cache, wrapper } = setup()
    await mutations[0]!.run(wrapper)
    expect(stale(cache, queryKeys.wines.search({ type: 'RED', page: 0 }))).toBe(true)
    expect(stale(cache, queryKeys.social.profile('someone-else'))).toBe(false)
    cache.clear()
  })
})

describe('a cellar entry already removed elsewhere', () => {
  const notFound = { status: 404, code: 'NOT_FOUND', message: '' }

  it('refreshes the cellar when removing it, so the card disappears', async () => {
    const { cache, wrapper } = setup()
    vi.spyOn(cellarService, 'removeWine').mockRejectedValue(notFound)
    const { result } = renderHook(() => useRemoveCellarEntry(), { wrapper })
    await act(async () => { await expect(result.current.mutateAsync('entry')).rejects.toBe(notFound) })
    expect(stale(cache, queryKeys.cellar.list({}))).toBe(true)
    cache.clear()
  })

  it('refreshes the cellar when editing it, so the card disappears', async () => {
    const { cache, wrapper } = setup()
    vi.spyOn(cellarService, 'updateWine').mockRejectedValue(notFound)
    const { result } = renderHook(() => useUpdateCellarEntry(), { wrapper })
    await act(async () => { await expect(result.current.mutateAsync({ cellarWineId: 'entry', updates: { rating: 3 } })).rejects.toBe(notFound) })
    expect(stale(cache, queryKeys.cellar.list({}))).toBe(true)
    cache.clear()
  })

  it('keeps the cellar as it is after any other failure', async () => {
    const { cache, wrapper } = setup()
    vi.spyOn(cellarService, 'removeWine').mockRejectedValue({ status: 500, code: 'INTERNAL_ERROR', message: '' })
    const { result } = renderHook(() => useRemoveCellarEntry(), { wrapper })
    await act(async () => { await expect(result.current.mutateAsync('entry')).rejects.toMatchObject({ status: 500 }) })
    expect(stale(cache, queryKeys.cellar.list({}))).toBe(false)
    cache.clear()
  })
})
