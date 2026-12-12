/**
 * useDeleteReview — delete a wine review mutation
 */
import { useMutation } from '@tanstack/react-query'
import { useInvalidateTastingViews } from '@hooks/queries/tastingCache'
import { winesService } from '@services/wines.service'

interface DeleteReviewVars {
  wineId: string
  reviewId: string
}

export function useDeleteReview() {
  const invalidateTastingViews = useInvalidateTastingViews()

  return useMutation<void, Error, DeleteReviewVars>({
    mutationFn: ({ wineId, reviewId }) =>
      winesService.deleteReview(wineId, reviewId),
    onSuccess: (_data, { wineId }) => invalidateTastingViews(wineId),
  })
}
