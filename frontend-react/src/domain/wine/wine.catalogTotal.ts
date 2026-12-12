/**
 * The public wine API never reports more than this many results per search (backend
 * `PublicWineCatalogAccessPolicy.MAX_RESULT_WINDOW`), so a total at the window is a floor.
 */
export const PUBLIC_RESULT_WINDOW = 500

/** A catalog result count: `exact` false means "more than `value`" (a lower bound, cap or estimate). */
export interface CatalogTotal {
  value: number
  exact: boolean
}

/**
 * Reads the search total with the server's `totalExact` flag. A server that sends no flag is trusted below the
 * public result window, as before the flag existed.
 */
export function catalogTotal(totalItems: number, totalExact: boolean | undefined): CatalogTotal {
  return { value: totalItems, exact: totalExact ?? totalItems < PUBLIC_RESULT_WINDOW }
}
