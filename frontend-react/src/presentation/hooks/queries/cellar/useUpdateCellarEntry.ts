/**
 * useUpdateCellarEntry — mutation hook for updating a cellar entry (rating, price, notes)
 *
 * Follows architecture: hook → service → client (no direct client access).
 */
import { useMutation } from '@tanstack/react-query'
import { useInvalidateTastingViews } from '@hooks/queries/tastingCache'
import { cellarService } from '@services/cellar.service'
import { isNotFoundError } from '@presentation/feedback/illustratedState'
import type { UpdateCellarEntryOptions } from '@domain/cellar/cellar.types'

export function useUpdateCellarEntry() {
  const invalidateTastingViews = useInvalidateTastingViews()

  return useMutation({
    mutationFn: ({ cellarWineId, updates }: { cellarWineId: string; updates: UpdateCellarEntryOptions }) =>
      cellarService.updateWine(cellarWineId, updates),
    onSuccess: () => invalidateTastingViews(),
    // The entry was removed elsewhere (another tab or the app): refresh so its card disappears.
    onError: (error) => { if (isNotFoundError(error)) invalidateTastingViews() },
  })
}

