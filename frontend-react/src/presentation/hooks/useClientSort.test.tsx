import { act, renderHook } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { useClientSort } from './useClientSort'

type Row = { id: string; total: number }
const rows: Row[] = [{ id: 'a', total: 2 }, { id: 'b', total: 5 }, { id: 'c', total: 1 }]
const accessors = { total: (row: Row) => row.total }

describe('useClientSort', () => {
  it('keeps the loaded order until a column is chosen', () => {
    const { result } = renderHook(() => useClientSort(rows, accessors))
    expect(result.current.sort).toBeUndefined()
    expect(result.current.rows).toBe(rows)
  })

  it('orders the loaded rows ascending, then descending', () => {
    const { result } = renderHook(() => useClientSort(rows, accessors))
    act(() => result.current.toggleSort('total'))
    expect(result.current.sort).toEqual({ sortBy: 'total', sortDirection: 'asc' })
    expect(result.current.rows.map((row) => row.id)).toEqual(['c', 'a', 'b'])
    act(() => result.current.toggleSort('total'))
    expect(result.current.rows.map((row) => row.id)).toEqual(['b', 'a', 'c'])
  })
})
