/**
 * Column order for the staff lists. The paginated lists are ordered by the
 * backend (`sortBy` + `sortDirection`); the small lists that load every row are
 * ordered in the browser with `sortRows`.
 */

export type SortDirection = 'asc' | 'desc'

export interface ListSort<K extends string = string> {
  sortBy: K
  sortDirection: SortDirection
}

/** The columns each staff list endpoint accepts as `sortBy` (see "Staff list order" in the backend API docs). */
export const ADMIN_LIST_SORT_KEYS = {
  wines: ['name', 'wineType', 'ratingAverage', 'isActive'],
  wineries: ['name', 'establishedYear'],
  events: ['title', 'type', 'status', 'startDate', 'locationCity', 'currentAttendees'],
  routes: ['name', 'status', 'estimatedDuration'],
  users: ['username', 'email', 'status', 'lastLoginAt'],
  reviews: ['rating', 'title', 'likesCount', 'createdAt'],
  wineSubmissions: ['wineName', 'wineryName', 'status', 'createdAt'],
} as const

type SortKeysOf<L extends keyof typeof ADMIN_LIST_SORT_KEYS> = (typeof ADMIN_LIST_SORT_KEYS)[L][number]
export type AdminWineSortKey = SortKeysOf<'wines'>
export type AdminWinerySortKey = SortKeysOf<'wineries'>
export type AdminEventSortKey = SortKeysOf<'events'>
export type AdminRouteSortKey = SortKeysOf<'routes'>
export type AdminUserSortKey = SortKeysOf<'users'>
export type AdminReviewSortKey = SortKeysOf<'reviews'>
export type AdminWineSubmissionSortKey = SortKeysOf<'wineSubmissions'>

/** Reads a sort from raw values (a URL query): an unknown column means no sort, an unknown direction means ascending. */
export function parseListSort<K extends string>(
  keys: readonly K[],
  sortBy: string | null | undefined,
  sortDirection: string | null | undefined,
): ListSort<K> | undefined {
  if (!sortBy || !(keys as readonly string[]).includes(sortBy)) return undefined
  return { sortBy: sortBy as K, sortDirection: sortDirection?.toLowerCase() === 'desc' ? 'desc' : 'asc' }
}

/** Clicking the active column flips its direction; clicking another column starts it ascending. */
export function nextListSort<K extends string>(current: ListSort<K> | undefined, key: K): ListSort<K> {
  if (current?.sortBy === key) return { sortBy: key, sortDirection: current.sortDirection === 'asc' ? 'desc' : 'asc' }
  return { sortBy: key, sortDirection: 'asc' }
}

/** Request params for a list: nothing without a sort, so the backend keeps its default order. */
export function toListSortParams(sort: ListSort | undefined): Partial<ListSort> {
  return sort ? { sortBy: sort.sortBy, sortDirection: sort.sortDirection } : {}
}

/** Whether a failed list request was rejected for its `sortBy` or `sortDirection` (400 with that field in the details). */
export function isInvalidSortField(error: unknown): boolean {
  if (typeof error !== 'object' || error === null) return false
  const { status, details } = error as { status?: number; details?: Record<string, unknown> }
  return status === 400 && !!details && ('sortBy' in details || 'sortDirection' in details)
}

export type SortValue = string | number | null | undefined
export type SortAccessors<T, K extends string> = Record<K, (row: T) => SortValue>

const collator = new Intl.Collator(undefined, { numeric: true, sensitivity: 'base' })

function compareValues(left: SortValue, right: SortValue): number {
  if (typeof left === 'number' && typeof right === 'number') return left - right
  return collator.compare(String(left), String(right))
}

/**
 * Orders loaded rows by one column. Text ignores case and reads numbers inside
 * it; empty values always go last; ties keep their loaded order. Without a sort
 * the same array is returned.
 */
export function sortRows<T, K extends string>(rows: T[], sort: ListSort<K> | undefined, accessors: SortAccessors<T, K>): T[] {
  if (!sort) return rows
  const read = accessors[sort.sortBy]
  const direction = sort.sortDirection === 'asc' ? 1 : -1
  return [...rows].sort((a, b) => {
    const left = read(a)
    const right = read(b)
    const leftEmpty = left === null || left === undefined || left === ''
    const rightEmpty = right === null || right === undefined || right === ''
    if (leftEmpty || rightEmpty) return Number(leftEmpty) - Number(rightEmpty)
    return compareValues(left, right) * direction
  })
}
