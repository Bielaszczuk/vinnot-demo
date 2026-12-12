/**
 * useRemoveCellarEntry — mutation hook for removing a wine from the cellar
 *
 * Follows architecture: hook → service → client (no direct client access).
 */
import { useMutation } from '@tanstack/react-query'
import { useInvalidateTastingViews } from '@hooks/queries/tastingCache'
import { cellarService } from '@services/cellar.service'
import { isNotFoundError } from '@presentation/feedback/illustratedState'

export function useRemoveCellarEntry() {
  const invalidateTastingViews = useInvalidateTastingViews()

  return useMutation({
    mutationFn: (cellarWineId: string) => cellarService.removeWine(cellarWineId),
    onSuccess: () => invalidateTastingViews(),
    // The entry was removed elsewhere (another tab or the app): refresh so its card disappears.
    onError: (error) => { if (isNotFoundError(error)) invalidateTastingViews() },
  })
}

