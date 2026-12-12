import { act, renderHook } from '@testing-library/react'
import { createElement, type PropsWithChildren } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { useAdminReviewsViewModel } from './useAdminReviewsViewModel'

const mocks = vi.hoisted(() => ({ list: vi.fn(), remove: vi.fn(), toast: vi.fn() }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ hasRole: (role: string) => role === 'ROLE_MODERATOR' }) }))
vi.mock('@hooks/queries/admin/useAdminReviews', () => ({ useAdminReviews: (...args: unknown[]) => mocks.list(...args) }))
vi.mock('@hooks/queries/admin/useAdminReviewMutations', () => ({ useDeleteAdminReview: () => ({ mutateAsync: mocks.remove }) }))

function at(url: string) {
  return ({ children }: PropsWithChildren) => createElement(MemoryRouter, { initialEntries: [url] }, children)
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.list.mockReturnValue({ data: { items: [], totalItems: 41 }, isLoading: false, isError: false, refetch: vi.fn() })
  mocks.remove.mockResolvedValue(undefined)
})

it('starts searching what a report link asks for', () => {
  const { result } = renderHook(useAdminReviewsViewModel, { wrapper: at('/admin/reviews?search=ana_wines') })
  expect(result.current.search).toBe('ana_wines')
  expect(mocks.list).toHaveBeenLastCalledWith(0, 20, 'ana_wines', undefined)
})

it('lists every review without a search and searches only when asked', () => {
  const { result } = renderHook(useAdminReviewsViewModel, { wrapper: at('/admin/reviews') })
  expect(mocks.list).toHaveBeenLastCalledWith(0, 20, undefined, undefined)
  expect(result.current.totalPages).toBe(3)
  expect(result.current.canDelete).toBe(true)
  act(() => result.current.setPage(2))
  act(() => result.current.setSearch('Malbec'))
  expect(mocks.list).toHaveBeenLastCalledWith(2, 20, undefined, undefined)
  act(() => result.current.handleSearch())
  expect(result.current.page).toBe(0)
  expect(mocks.list).toHaveBeenLastCalledWith(0, 20, 'Malbec', undefined)
})

it('deletes the confirmed review and closes the confirmation', async () => {
  const { result } = renderHook(useAdminReviewsViewModel, { wrapper: at('/admin/reviews') })
  await act(() => result.current.handleDelete())
  expect(mocks.remove).not.toHaveBeenCalled()
  act(() => result.current.openDeleteConfirm('r1'))
  expect(result.current.confirmDeleteId).toBe('r1')
  await act(() => result.current.handleDelete())
  expect(mocks.remove).toHaveBeenCalledWith('r1')
  expect(result.current.confirmDeleteId).toBeNull()
})

it('lists in the column order kept in the URL and returns to the first page when it changes', () => {
  const { result } = renderHook(useAdminReviewsViewModel, { wrapper: at('/admin/reviews?sortBy=createdAt&sortDirection=desc') })
  expect(result.current.sort).toEqual({ sortBy: 'createdAt', sortDirection: 'desc' })
  expect(mocks.list).toHaveBeenLastCalledWith(0, 20, undefined, { sortBy: 'createdAt', sortDirection: 'desc' })
  act(() => result.current.setPage(2))
  act(() => result.current.toggleSort('createdAt'))
  expect(result.current.page).toBe(0)
  expect(mocks.list).toHaveBeenLastCalledWith(0, 20, undefined, { sortBy: 'createdAt', sortDirection: 'asc' })
  act(() => result.current.toggleSort('likesCount'))
  expect(mocks.list).toHaveBeenLastCalledWith(0, 20, undefined, { sortBy: 'likesCount', sortDirection: 'asc' })
})

it('drops a sort the backend rejects and lists in the default order with a notice', () => {
  const rejected = { status: 400, message: 'Validation failed', details: [{ field: 'sortBy', message: 'unknown' }] }
  mocks.list.mockImplementation((_page: number, _size: number, _search?: string, sort?: unknown) => (
    sort
      ? { data: undefined, isLoading: false, isError: true, error: rejected, refetch: vi.fn() }
      : { data: { items: [], totalItems: 0 }, isLoading: false, isError: false, error: null, refetch: vi.fn() }
  ))
  const { result } = renderHook(useAdminReviewsViewModel, { wrapper: at('/admin/reviews?sortBy=rating&sortDirection=asc') })
  expect(result.current.sort).toBeUndefined()
  expect(result.current.isError).toBe(false)
  expect(mocks.list).toHaveBeenLastCalledWith(0, 20, undefined, undefined)
  expect(mocks.toast).toHaveBeenCalledWith({ type: 'info', message: 'admin.sort.invalid' })
})
