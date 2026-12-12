/**
 * SortableHeader — a staff table column header that orders the list by its column.
 *
 * The `th` carries `aria-sort`; the label is a button (keyboard and screen
 * reader friendly) with an arrow for the current direction. It keeps the look
 * and size of a plain header: pass the same `th` classes the table already uses.
 */
import { ArrowDown, ArrowUp, ChevronsUpDown } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { ListSort } from '@domain/admin/adminListSort'

interface SortableHeaderProps<K extends string> {
  label: string
  sortKey: K
  sort: ListSort<K> | undefined
  onSort: (key: K) => void
  className?: string
}

export function SortableHeader<K extends string>({ label, sortKey, sort, onSort, className }: SortableHeaderProps<K>) {
  const { t } = useTranslation()
  const direction = sort?.sortBy === sortKey ? sort.sortDirection : undefined
  const ariaSort = direction === 'asc' ? 'ascending' : direction === 'desc' ? 'descending' : 'none'
  const Icon = direction === 'asc' ? ArrowUp : direction === 'desc' ? ArrowDown : ChevronsUpDown

  return (
    <th className={className} aria-sort={ariaSort} scope="col">
      <button
        type="button"
        onClick={() => onSort(sortKey)}
        title={t('admin.sort.by', { column: label })}
        className={`inline-flex items-center gap-1 rounded uppercase transition-colors hover:text-gray-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-wine-500/40 ${direction ? 'text-gray-800' : ''}`}
      >
        {label}
        <Icon data-sort-icon={direction ?? 'none'} aria-hidden="true" className={`h-3 w-3 shrink-0 ${direction ? '' : 'opacity-40'}`} />
      </button>
    </th>
  )
}
