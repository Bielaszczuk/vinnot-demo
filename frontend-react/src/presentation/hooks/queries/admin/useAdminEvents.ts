/**
 * useAdminEvents — paginated admin event list query
 */
import { useMutation, useQuery, keepPreviousData } from '@tanstack/react-query'
import { queryKeys } from '@hooks/queries/queryKeys'
import { adminService } from '@services/admin.service'
import type { AdminEventSortKey, ListSort } from '@domain/admin/adminListSort'
import type { AdminPaginatedResult, AdminEvent } from '@domain/admin/admin.types'

export function useAdminEvents(page: number, size: number, search?: string, sort?: ListSort<AdminEventSortKey>) {
  return useQuery<AdminPaginatedResult<AdminEvent>>({
    queryKey: queryKeys.admin.events.list({ page, size, search, sort }),
    queryFn: () => adminService.getEvents(page, size, search, sort),
    placeholderData: keepPreviousData,
  })
}

export function useAdminEventDetail() {
  return useMutation<AdminEvent, Error, string>({
    mutationFn: (eventId: string) => adminService.getEvent(eventId),
  })
}
