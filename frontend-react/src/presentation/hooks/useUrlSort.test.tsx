import { act, renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useInvalidSortReset, useUrlSort } from './useUrlSort'

const mocks = vi.hoisted(() => ({ toast: vi.fn() }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))

const keys = ['name', 'createdAt'] as const

function renderSort(url: string, onSortChange = vi.fn()) {
  const wrapper = ({ children }: { children: ReactNode }) => <MemoryRouter initialEntries={[url]}>{children}</MemoryRouter>
  const view = renderHook(() => ({ sort: useUrlSort(keys, onSortChange), location: useLocation() }), { wrapper })
  return { ...view, onSortChange }
}

describe('useUrlSort', () => {
  beforeEach(() => vi.clearAllMocks())

  it('has no sort by default', () => {
    const { result } = renderSort('/admin/wines')
    expect(result.current.sort.sort).toBeUndefined()
  })

  it('reads the sort kept in the URL and ignores an unknown column', () => {
    expect(renderSort('/admin/wines?sortBy=createdAt&sortDirection=desc').result.current.sort.sort)
      .toEqual({ sortBy: 'createdAt', sortDirection: 'desc' })
    expect(renderSort('/admin/wines?sortBy=password&sortDirection=desc').result.current.sort.sort).toBeUndefined()
  })

  it('writes the sort to the URL, keeps other params and asks for the first page', () => {
    const { result, onSortChange } = renderSort('/admin/reviews?search=malbec&page=3')
    act(() => result.current.sort.toggleSort('name'))
    expect(result.current.sort.sort).toEqual({ sortBy: 'name', sortDirection: 'asc' })
    const params = new URLSearchParams(result.current.location.search)
    expect(params.get('sortBy')).toBe('name')
    expect(params.get('sortDirection')).toBe('asc')
    expect(params.get('search')).toBe('malbec')
    expect(params.has('page')).toBe(false)
    expect(onSortChange).toHaveBeenCalledTimes(1)
  })

  it('flips the active column and starts another one ascending', () => {
    const { result } = renderSort('/admin/wines?sortBy=name&sortDirection=asc')
    act(() => result.current.sort.toggleSort('name'))
    expect(result.current.sort.sort).toEqual({ sortBy: 'name', sortDirection: 'desc' })
    act(() => result.current.sort.toggleSort('createdAt'))
    expect(result.current.sort.sort).toEqual({ sortBy: 'createdAt', sortDirection: 'asc' })
  })

  it('clears the sort from the URL', () => {
    const { result, onSortChange } = renderSort('/admin/wines?sortBy=name&sortDirection=desc&search=x')
    act(() => result.current.sort.clearSort())
    expect(result.current.sort.sort).toBeUndefined()
    expect(result.current.location.search).toBe('?search=x')
    expect(onSortChange).toHaveBeenCalledTimes(1)
  })
})

describe('useInvalidSortReset', () => {
  beforeEach(() => vi.clearAllMocks())

  it('clears the sort with a notice when the backend rejects the sort params', () => {
    const clearSort = vi.fn()
    const error = { status: 400, message: 'Validation failed', details: [{ field: 'sortBy', message: 'unknown' }] }
    renderHook(() => useInvalidSortReset(error, clearSort))
    expect(clearSort).toHaveBeenCalledTimes(1)
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'info', message: 'admin.sort.invalid' })
  })

  it('leaves the sort alone for any other failure or no failure', () => {
    const clearSort = vi.fn()
    renderHook(() => useInvalidSortReset(null, clearSort))
    renderHook(() => useInvalidSortReset({ status: 500, message: 'boom' }, clearSort))
    renderHook(() => useInvalidSortReset({ status: 400, message: 'bad', details: [{ field: 'search', message: 'long' }] }, clearSort))
    expect(clearSort).not.toHaveBeenCalled()
    expect(mocks.toast).not.toHaveBeenCalled()
  })
})
