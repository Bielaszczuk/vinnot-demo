/**
 * useUpdateReview — update a wine review mutation
 */

import { useMutation } from '@tanstack/react-query'
import { useInvalidateTastingViews } from '@hooks/queries/tastingCache'
import { winesService } from '@services/wines.service'
import type { WineReview } from '@domain/wine/wine.types'

interface UpdateReviewVars {
  wineId: string
  reviewId: string
  rating: number
  title?: string
  comment?: string
  /** A year sets the vintage, `null` clears it, `undefined` keeps the stored one. */
  vintage?: number | null
}

export function useUpdateReview() {
  const invalidateTastingViews = useInvalidateTastingViews()

  return useMutation<WineReview, Error, UpdateReviewVars>({
    mutationFn: ({ wineId, reviewId, rating, title, comment, vintage }) =>
      winesService.updateReview(wineId, reviewId, rating, title, comment, vintage),
    onSuccess: (_data, { wineId }) => invalidateTastingViews(wineId),
  })
}

