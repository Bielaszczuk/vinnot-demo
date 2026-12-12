/**
 * useCellarQuickAdd — mutation hook for quick-adding a wine to cellar
 *
 * Used by CellarQuickAddModal in the wine module.
 * Follows architecture: hook → service → client (no direct client access).
 */
import { useMutation } from '@tanstack/react-query'
import { useInvalidateTastingViews } from '@hooks/queries/tastingCache'
import { cellarService } from '@services/cellar.service'

interface QuickAddPayload {
  wineId: string
  rating: number | null
  purchasePrice: number | null
  notes: string | null
  vintage?: number | null
}

export function useCellarQuickAdd() {
  const invalidateTastingViews = useInvalidateTastingViews()

  return useMutation({
    mutationFn: (payload: QuickAddPayload) =>
      cellarService.quickAddWine(payload),
    onSuccess: (_data, { wineId }) => invalidateTastingViews(wineId),
  })
}

