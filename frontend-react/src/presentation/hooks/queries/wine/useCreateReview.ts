/**
 * useCreateReview — create a wine review mutation
 */
import { useMutation } from '@tanstack/react-query'
import { useInvalidateTastingViews } from '@hooks/queries/tastingCache'
import { winesService } from '@services/wines.service'
import type { WineReview } from '@domain/wine/wine.types'

interface CreateReviewVars {
  wineId: string
  rating: number
  title?: string
  comment?: string
  vintage?: number | null
}

export function useCreateReview() {
  const invalidateTastingViews = useInvalidateTastingViews()

  return useMutation<WineReview, Error, CreateReviewVars>({
    mutationFn: ({ wineId, rating, title, comment, vintage }) =>
      winesService.addReview(wineId, rating, title, comment, vintage),
    onSuccess: (_data, { wineId }) => invalidateTastingViews(wineId),
  })
}
