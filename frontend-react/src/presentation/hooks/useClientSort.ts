import { useCallback, useMemo, useState } from 'react'
import { nextListSort, sortRows, type ListSort, type SortAccessors } from '@domain/admin/adminListSort'

/**
 * Column order for a small staff table that already holds every row (no
 * pagination): the rows are ordered in the browser. Same click rule as the
 * paginated lists; the order lives in component state because several of these
 * tables share one page.
 */
export function useClientSort<T, K extends string>(rows: T[], accessors: SortAccessors<T, K>) {
  const [sort, setSort] = useState<ListSort<K>>()
  const toggleSort = useCallback((key: K) => setSort((current) => nextListSort(current, key)), [])
  const sorted = useMemo(() => sortRows(rows, sort, accessors), [rows, sort, accessors])
  return { sort, toggleSort, rows: sorted }
}
