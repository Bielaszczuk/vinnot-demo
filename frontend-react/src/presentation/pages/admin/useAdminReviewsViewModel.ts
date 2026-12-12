import { useState, useCallback } from 'react'
import { useInvalidSortReset, useUrlSort } from '@hooks/useUrlSort'
import { ADMIN_LIST_SORT_KEYS } from '@domain/admin/adminListSort'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '@hooks/useAuth'
import { useAdminReviews } from '@hooks/queries/admin/useAdminReviews'
import { useDeleteAdminReview } from '@hooks/queries/admin/useAdminReviewMutations'
import { ROLES } from '@config/roles'

const PAGE_SIZE = 20

export function useAdminReviewsViewModel() {
  const { t } = useTranslation()
  const { hasRole } = useAuth()
  const canDelete = hasRole(ROLES.ADMIN) || hasRole(ROLES.MODERATOR)

  // A report's "Review content" link opens the list already searched (`?search=`).
  const [params] = useSearchParams()
  const initialSearch = params.get('search')?.trim() ?? ''
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState(initialSearch)
  const [activeSearch, setActiveSearch] = useState(initialSearch)
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null)

  const resetPage = useCallback(() => setPage(0), [])
  const { sort, toggleSort, clearSort } = useUrlSort(ADMIN_LIST_SORT_KEYS.reviews, resetPage)
  const { data, isLoading, isError, error, refetch } = useAdminReviews(
    page,
    PAGE_SIZE,
    activeSearch || undefined,
    sort,
  )
  useInvalidSortReset(error, clearSort)
  const deleteMutation = useDeleteAdminReview()

  const reviews = data?.items ?? []
  const totalItems = data?.totalItems ?? 0
  const totalPages = Math.ceil(totalItems / PAGE_SIZE)

  const handleSearch = useCallback(() => {
    setPage(0)
    setActiveSearch(search)
  }, [search])

  const openDeleteConfirm = useCallback((reviewId: string) => {
    setConfirmDeleteId(reviewId)
  }, [])

  const closeDeleteConfirm = useCallback(() => {
    setConfirmDeleteId(null)
  }, [])

  const handleDelete = useCallback(async () => {
    if (!confirmDeleteId) return
    await deleteMutation.mutateAsync(confirmDeleteId)
    closeDeleteConfirm()
  }, [closeDeleteConfirm, confirmDeleteId, deleteMutation])

  return {
    t,
    canDelete,
    page,
    setPage,
    sort,
    toggleSort,
    search,
    setSearch,
    isLoading,
    isError,
    refetch,
    reviews,
    totalItems,
    totalPages,
    confirmDeleteId,
    handleSearch,
    openDeleteConfirm,
    closeDeleteConfirm,
    handleDelete,
  }
}
