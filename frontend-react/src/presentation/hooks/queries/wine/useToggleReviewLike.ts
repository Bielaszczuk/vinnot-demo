/**
 * useToggleReviewLike — toggle helpful/like on a wine review
 */

import { useMutation, useQueryClient } from '@tanstack/react-query'
import { queryKeys } from '@hooks/queries/queryKeys'
import { invalidateMyPoints } from '@hooks/queries/user/pointsCache'
import { winesService } from '@services/wines.service'
import type { ReviewLikeState } from '@domain/wine/wine.types'

interface ToggleReviewLikeVars {
  wineId: string
  reviewId: string
  liked: boolean
}

export function useToggleReviewLike() {
  const queryClient = useQueryClient()

  // Both calls are idempotent and answer the settled state, so a like changed in another tab never errors.
  return useMutation<ReviewLikeState, Error, ToggleReviewLikeVars>({
    mutationFn: ({ wineId, reviewId, liked }) => liked
      ? winesService.unmarkReviewHelpful(wineId, reviewId)
      : winesService.markReviewHelpful(wineId, reviewId),
    onSuccess: (_data, { wineId }) => {
      void queryClient.invalidateQueries({ queryKey: queryKeys.wines.detail(wineId) })
      // A like on one's own review counts too.
      invalidateMyPoints(queryClient)
    },
  })
}

