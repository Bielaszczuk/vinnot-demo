/**
 * useAdminWines — paginated admin wine list query
 */
import { useQuery, keepPreviousData } from '@tanstack/react-query'
import { queryKeys } from '@hooks/queries/queryKeys'
import { adminService } from '@services/admin.service'
import type { AdminWineSortKey, ListSort } from '@domain/admin/adminListSort'
import type { AdminPaginatedResult, AdminWine } from '@domain/admin/admin.types'

export function useAdminWines(page: number, size: number, search?: string, sort?: ListSort<AdminWineSortKey>) {
  return useQuery<AdminPaginatedResult<AdminWine>>({
    queryKey: queryKeys.admin.wines.list({ page, size, search, sort }),
    queryFn: () => adminService.getWines(page, size, search, sort),
    placeholderData: keepPreviousData,
  })
}

export function useAdminWineDetail(id: string | undefined) {
  return useQuery<AdminWine>({
    queryKey: queryKeys.admin.wines.detail(id ?? ''),
    queryFn: () => adminService.getWine(id!),
    enabled: !!id,
  })
}

