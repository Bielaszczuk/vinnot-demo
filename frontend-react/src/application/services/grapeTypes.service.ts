/**
 * Grape Types Service
 *
 * Application service layer for grape type reference data.
 * Orchestrates: API client calls -> domain model returns.
 */

import { grapeTypesClient, type GrapeTypeDto } from '@api/clients/grapeTypes.client'

/**
 * The two entries of the `OTHER` category that are not a grape: a blend and the catch-all "other grape". Their
 * stored names (`Blend`, `Otra`) are not translated by the API, so the interface labels them.
 */
export type GrapeCatchAll = 'BLEND' | 'OTHER'

export interface GrapeType {
  id: string
  name: string
  /** `null` for a named grape variety. */
  catchAll: GrapeCatchAll | null
}

function catchAllOf(dto: GrapeTypeDto): GrapeCatchAll | null {
  if (dto.category !== 'OTHER') return null
  return dto.name.trim().toLowerCase() === 'blend' ? 'BLEND' : 'OTHER'
}

function mapGrapeTypeFromDto(dto: GrapeTypeDto): GrapeType {
  return {
    id: dto.id,
    name: dto.name,
    catchAll: catchAllOf(dto),
  }
}

export const grapeTypesService = {
  /**
   * Get all grape types
   */
  async getGrapeTypes(): Promise<GrapeType[]> {
    const dtos = await grapeTypesClient.getGrapeTypes()
    return dtos.map(mapGrapeTypeFromDto)
  },
}

export default grapeTypesService

