import { describe, expect, it } from 'vitest'
import {
  ADMIN_LIST_SORT_KEYS,
  isInvalidSortField,
  nextListSort,
  parseListSort,
  sortRows,
  toListSortParams,
} from './adminListSort'

const keys = ['name', 'createdAt'] as const

describe('parseListSort', () => {
  it('reads an accepted column and its direction, ignoring case', () => {
    expect(parseListSort(keys, 'name', 'DESC')).toEqual({ sortBy: 'name', sortDirection: 'desc' })
    expect(parseListSort(keys, 'createdAt', 'asc')).toEqual({ sortBy: 'createdAt', sortDirection: 'asc' })
  })

  it('falls back to ascending when the direction is missing or unknown', () => {
    expect(parseListSort(keys, 'name', null)).toEqual({ sortBy: 'name', sortDirection: 'asc' })
    expect(parseListSort(keys, 'name', 'sideways')).toEqual({ sortBy: 'name', sortDirection: 'asc' })
  })

  it('returns no sort for a missing or unknown column', () => {
    expect(parseListSort(keys, null, 'desc')).toBeUndefined()
    expect(parseListSort(keys, 'password', 'desc')).toBeUndefined()
  })
})

describe('nextListSort', () => {
  it('starts a new column ascending', () => {
    expect(nextListSort(undefined, 'name')).toEqual({ sortBy: 'name', sortDirection: 'asc' })
    expect(nextListSort({ sortBy: 'name', sortDirection: 'desc' }, 'createdAt')).toEqual({ sortBy: 'createdAt', sortDirection: 'asc' })
  })

  it('toggles the direction of the active column', () => {
    expect(nextListSort({ sortBy: 'name', sortDirection: 'asc' }, 'name')).toEqual({ sortBy: 'name', sortDirection: 'desc' })
    expect(nextListSort({ sortBy: 'name', sortDirection: 'desc' }, 'name')).toEqual({ sortBy: 'name', sortDirection: 'asc' })
  })
})

describe('toListSortParams', () => {
  it('sends nothing without a sort and both params with one', () => {
    expect(toListSortParams(undefined)).toEqual({})
    expect(toListSortParams({ sortBy: 'name', sortDirection: 'desc' })).toEqual({ sortBy: 'name', sortDirection: 'desc' })
  })
})

describe('isInvalidSortField', () => {
  it('recognises a validation error on the sort params only', () => {
    expect(isInvalidSortField({ status: 400, details: { sortBy: ['unknown'] } })).toBe(true)
    expect(isInvalidSortField({ status: 400, details: { sortDirection: ['unknown'] } })).toBe(true)
    expect(isInvalidSortField({ status: 400, details: { search: ['too long'] } })).toBe(false)
    expect(isInvalidSortField({ status: 500, details: { sortBy: ['unknown'] } })).toBe(false)
    expect(isInvalidSortField({ status: 400 })).toBe(false)
    expect(isInvalidSortField(null)).toBe(false)
  })
})

describe('sortRows', () => {
  type Row = { id: string; name: string | null; count: number }
  const rows: Row[] = [
    { id: '1', name: 'beta', count: 2 },
    { id: '2', name: null, count: 10 },
    { id: '3', name: 'Alpha', count: 2 },
    { id: '4', name: 'alpha 10', count: 1 },
    { id: '5', name: 'alpha 9', count: 1 },
  ]
  const accessors = { name: (row: Row) => row.name, count: (row: Row) => row.count }

  it('keeps the loaded order without a sort', () => {
    expect(sortRows(rows, undefined, accessors)).toBe(rows)
  })

  it('sorts text ignoring case and numbers inside it, with empty values last', () => {
    expect(sortRows(rows, { sortBy: 'name', sortDirection: 'asc' }, accessors).map((row) => row.id)).toEqual(['3', '5', '4', '1', '2'])
    expect(sortRows(rows, { sortBy: 'name', sortDirection: 'desc' }, accessors).map((row) => row.id)).toEqual(['1', '4', '5', '3', '2'])
  })

  it('sorts numbers and keeps ties in their loaded order', () => {
    expect(sortRows(rows, { sortBy: 'count', sortDirection: 'asc' }, accessors).map((row) => row.id)).toEqual(['4', '5', '1', '3', '2'])
    expect(sortRows(rows, { sortBy: 'count', sortDirection: 'desc' }, accessors).map((row) => row.id)).toEqual(['2', '1', '3', '4', '5'])
  })

  it('does not change the loaded array', () => {
    const copy = [...rows]
    sortRows(rows, { sortBy: 'count', sortDirection: 'asc' }, accessors)
    expect(rows).toEqual(copy)
  })
})

describe('ADMIN_LIST_SORT_KEYS', () => {
  it('matches the columns each staff list endpoint accepts', () => {
    expect(ADMIN_LIST_SORT_KEYS).toEqual({
      wines: ['name', 'wineType', 'ratingAverage', 'isActive'],
      wineries: ['name', 'establishedYear'],
      events: ['title', 'type', 'status', 'startDate', 'locationCity', 'currentAttendees'],
      routes: ['name', 'status', 'estimatedDuration'],
      users: ['username', 'email', 'status', 'lastLoginAt'],
      reviews: ['rating', 'title', 'likesCount', 'createdAt'],
      wineSubmissions: ['wineName', 'wineryName', 'status', 'createdAt'],
    })
  })
})
