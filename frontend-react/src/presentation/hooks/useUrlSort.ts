import { useCallback, useEffect, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router-dom'
import { useToast } from '@hooks/useToast'
import { isInvalidSortField, nextListSort, parseListSort, type ListSort } from '@domain/admin/adminListSort'
import { normalizeError } from '@shared/utils/apiError'

/**
 * Column order of a paginated staff list, kept in the URL (`?sortBy=&sortDirection=`)
 * so it survives reloads, Back and shared links. Only the given columns are read;
 * anything else means the backend's default order. Clicking the active column
 * flips its direction, another column starts ascending. Every change drops a
 * `page` from the URL and calls `onSortChange`, so the list returns to its first page.
 */
export function useUrlSort<K extends string>(keys: readonly K[], onSortChange?: () => void) {
  const [searchParams, setSearchParams] = useSearchParams()
  const sortBy = searchParams.get('sortBy')
  const sortDirection = searchParams.get('sortDirection')
  const sort = useMemo(() => parseListSort(keys, sortBy, sortDirection), [keys, sortBy, sortDirection])

  const writeSort = useCallback((next: ListSort<K> | undefined) => {
    setSearchParams((current) => {
      const params = new URLSearchParams(current)
      params.delete('page')
      if (next) {
        params.set('sortBy', next.sortBy)
        params.set('sortDirection', next.sortDirection)
      } else {
        params.delete('sortBy')
        params.delete('sortDirection')
      }
      return params
    }, { replace: true })
    onSortChange?.()
  }, [setSearchParams, onSortChange])

  const toggleSort = useCallback((key: K) => writeSort(nextListSort(sort, key)), [writeSort, sort])
  const clearSort = useCallback(() => writeSort(undefined), [writeSort])

  return { sort, toggleSort, clearSort }
}

/**
 * When the backend rejects a list request for its `sortBy` or `sortDirection`
 * (400 with that field in the details), the sort is cleared so the list loads in
 * its default order, with a non-blocking notice.
 */
export function useInvalidSortReset(error: unknown, clearSort: () => void) {
  const { t } = useTranslation()
  const { addToast } = useToast()
  const invalid = !!error && isInvalidSortField(normalizeError(error))
  useEffect(() => {
    if (!invalid) return
    clearSort()
    addToast({ type: 'info', message: t('admin.sort.invalid') })
  }, [invalid, clearSort, addToast, t])
}
