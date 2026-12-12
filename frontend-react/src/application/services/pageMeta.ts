import type { PageMeta } from '@api/api.types'

/** Paging fields of a backend page wrapper; older endpoints may omit any of them. */
export interface PageWrapperMeta {
  pageNumber?: number
  pageSize?: number
  totalItems?: number | string
  totalPages?: number
  hasNext?: boolean
  hasPrevious?: boolean
}

/** Page metadata of a page wrapper, falling back to the requested page and size and to an empty page. */
export function mapPageMeta(response: PageWrapperMeta, page: number, pageSize: number): PageMeta {
  return {
    pageNumber: response.pageNumber ?? page,
    pageSize: response.pageSize ?? pageSize,
    totalItems: Number(response.totalItems ?? 0),
    totalPages: response.totalPages ?? 0,
    hasNext: response.hasNext ?? false,
    hasPrevious: response.hasPrevious ?? false,
  }
}
