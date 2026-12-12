import { expect, it } from 'vitest'
import { mapPageMeta } from './pageMeta'

it('reads the paging fields the backend sends, as numbers', () => {
  expect(mapPageMeta({ pageNumber: 2, pageSize: 10, totalItems: '31', totalPages: 4, hasNext: true, hasPrevious: true }, 0, 20))
    .toEqual({ pageNumber: 2, pageSize: 10, totalItems: 31, totalPages: 4, hasNext: true, hasPrevious: true })
})

it('falls back to the requested page and an empty page when fields are missing', () => {
  expect(mapPageMeta({}, 3, 12))
    .toEqual({ pageNumber: 3, pageSize: 12, totalItems: 0, totalPages: 0, hasNext: false, hasPrevious: false })
})
