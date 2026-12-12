import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { winesService } from '@services/wines.service'
import { useWineSearch } from './useWineSearch'

vi.mock('@services/wines.service', () => ({ winesService: { getWines: vi.fn() } }))
vi.mock('@hooks/useDebounce', () => ({ useDebounce: (value: string) => value }))

function wrapper({ children }: { children: ReactNode }) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(winesService.getWines).mockResolvedValue({ wines: [], pagination: { totalItems: 0, totalPages: 0 } } as never)
})

describe('useWineSearch', () => {
  it('lists the catalog without search text by default', async () => {
    renderHook(() => useWineSearch('', {}, 0, 20), { wrapper })
    await waitFor(() => expect(winesService.getWines).toHaveBeenCalledWith({ search: undefined }, 0, 20))
  })

  it('waits for at least two typed characters when a search is required', async () => {
    const { rerender } = renderHook(({ text }) => useWineSearch(text, {}, 0, 20, true, true), { wrapper, initialProps: { text: 'm' } })
    await new Promise((resolve) => setTimeout(resolve, 20))
    expect(winesService.getWines).not.toHaveBeenCalled()
    rerender({ text: 'ma' })
    await waitFor(() => expect(winesService.getWines).toHaveBeenCalledWith({ search: 'ma' }, 0, 20))
  })
})
