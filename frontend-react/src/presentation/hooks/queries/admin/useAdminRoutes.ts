/**
 * useAdminRoutes — paginated admin route list and detail queries
 */
import { useQuery, keepPreviousData } from '@tanstack/react-query'
import { queryKeys } from '@hooks/queries/queryKeys'
import { adminService } from '@services/admin.service'
import type { AdminRouteSortKey, ListSort } from '@domain/admin/adminListSort'
import type { AdminPaginatedResult, AdminRoute } from '@domain/admin/admin.types'

export function useAdminRoutes(page: number, size: number, search?: string, sort?: ListSort<AdminRouteSortKey>) {
  return useQuery<AdminPaginatedResult<AdminRoute>>({
    queryKey: queryKeys.admin.routes.list({ page, size, search, sort }),
    queryFn: () => adminService.getRoutes(page, size, search, sort),
    placeholderData: keepPreviousData,
  })
}

export function useAdminRouteDetail(id: string | undefined) {
  return useQuery<AdminRoute>({
    queryKey: queryKeys.admin.routes.detail(id ?? ''),
    queryFn: () => adminService.getRoute(id!),
    enabled: !!id,
  })
}

