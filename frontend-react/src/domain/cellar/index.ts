/**
 * Cellar domain barrel export
 */

export type {
  CellarWine,
  AddToCellarOptions,
  UpdateCellarEntryOptions,
} from './cellar.types'

export { summarizeCellar } from './cellar.stats'
export type { CellarSummary, CellarTypeShare } from './cellar.stats'

export {
  mapCellarApiWineToWine,
  mapCellarEntryFromDto,
  mapCellarEntryFromDtoWithFallback,
} from './cellar.mappers'

