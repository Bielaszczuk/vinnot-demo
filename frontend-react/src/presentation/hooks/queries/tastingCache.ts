/**
 * Cache refresh shared by every mutation that changes the signed-in member's
 * reviews or cellar. A review and its cellar entry are kept in sync by the
 * backend, so both kinds of change make the same views stale.
 */
import { useQueryClient, type QueryClient } from '@tanstack/react-query'
import { useAuth } from '@hooks/useAuth'
import { queryKeys } from '@hooks/queries/queryKeys'
import { invalidateMyPoints } from '@hooks/queries/user/pointsCache'

/**
 * Marks stale the wine (when known), wine search and lists, the cellar, the
 * member's own public profile with its reviews and cellar, their stats and
 * points, pending moderation and the admin review views.
 */
export function invalidateTastingViews(
  queryClient: QueryClient,
  { wineId, userId }: { wineId?: string; userId?: string },
): void {
  const keys = [
    queryKeys.wines.searches(),
    queryKeys.wines.lists(),
    queryKeys.cellar.all,
    queryKeys.users.myStats(),
    queryKeys.community.all,
    queryKeys.admin.reviews.all(),
    queryKeys.admin.stats(),
    ...(wineId ? [queryKeys.wines.detail(wineId)] : []),
    ...(userId ? [queryKeys.social.profile(userId)] : []),
  ]
  for (const queryKey of keys) void queryClient.invalidateQueries({ queryKey })
  invalidateMyPoints(queryClient)
}

/** `invalidateTastingViews` bound to the query client and the signed-in member. */
export function useInvalidateTastingViews(): (wineId?: string) => void {
  const queryClient = useQueryClient()
  const { user } = useAuth()
  return (wineId) => invalidateTastingViews(queryClient, { wineId, userId: user?.id })
}
