import { afterEach, describe, expect, it, vi } from 'vitest'
import { adminCatalogSuggestionsClient } from '@api/clients/adminCatalogSuggestions.client'
import type { WineCatalogSuggestionDto } from '@api/dto/adminCatalogSuggestions.dto'
import { HttpError } from '@infrastructure/http/errors'
import { adminCatalogSuggestionsService, catalogSuggestionRefusal } from './adminCatalogSuggestions.service'

const dto: WineCatalogSuggestionDto = {
  id: 's-1', wineId: 'w-1', wineName: 'Gran Reserva', wineryName: null, field: 'COUNTRY',
  proposedValue: 'Argentina', proposedValues: ['Argentina'], confidence: 'MEDIUM', status: 'PENDING',
  catalogMatch: null, createdAt: '2026-11-17T10:00:00Z', reviewedAt: null,
  proposedComposition: null, proposedAltitude: null, sources: [{ url: 'https://www.bodega.com/vino', title: 'Ficha' }],
}

afterEach(() => vi.restoreAllMocks())

describe('admin catalog suggestions service', () => {
  it('maps the pending page and leaves out entries this build cannot show', async () => {
    vi.spyOn(adminCatalogSuggestionsClient, 'listPending').mockResolvedValue({
      items: [dto, { ...dto, id: 's-2', field: 'WINERY' as WineCatalogSuggestionDto['field'] }], totalItems: 2,
    })
    const page = await adminCatalogSuggestionsService.listPending(0, 20)
    expect(adminCatalogSuggestionsClient.listPending).toHaveBeenCalledWith(0, 20)
    expect(page.totalItems).toBe(2)
    expect(page.items.map((item) => item.id)).toEqual(['s-1'])
    expect(page.items[0]).toMatchObject({
      field: 'COUNTRY', confidence: 'MEDIUM', catalogMatch: null, wineryName: null,
      sources: [{ url: 'https://www.bodega.com/vino', title: 'Ficha' }],
    })
  })

  it('maps altitude suggestions with their range', async () => {
    vi.spyOn(adminCatalogSuggestionsClient, 'listPending').mockResolvedValue({
      items: [{ ...dto, field: 'ALTITUDE', proposedValue: '1100-1300', proposedValues: [], proposedAltitude: { minMeters: 1100, maxMeters: 1300 } }],
      totalItems: 1,
    })
    const page = await adminCatalogSuggestionsService.listPending(0, 20)
    expect(page.items[0]).toMatchObject({ field: 'ALTITUDE', proposedAltitude: { minMeters: 1100, maxMeters: 1300 } })
  })

  it('approves with the chosen catalog entry and rejects by id', async () => {
    const approve = vi.spyOn(adminCatalogSuggestionsClient, 'approve').mockResolvedValue({ ...dto, status: 'APPROVED' })
    const reject = vi.spyOn(adminCatalogSuggestionsClient, 'reject').mockResolvedValue({ ...dto, status: 'REJECTED' })
    await adminCatalogSuggestionsService.approve('s-1', 'c-1')
    await adminCatalogSuggestionsService.reject('s-1')
    expect(approve).toHaveBeenCalledWith('s-1', 'c-1')
    expect(reject).toHaveBeenCalledWith('s-1')
  })

  it('names the refusals the page can explain', () => {
    const refusal = (status: number, code: string) => catalogSuggestionRefusal(new HttpError(status, code, 'refused'))
    expect(refusal(422, 'CATALOG_SUGGESTION_OUTDATED')).toBe('CATALOG_SUGGESTION_OUTDATED')
    expect(refusal(422, 'CATALOG_SUGGESTION_UNRESOLVED')).toBe('CATALOG_SUGGESTION_UNRESOLVED')
    expect(refusal(422, 'CATALOG_SUGGESTION_ALREADY_REVIEWED')).toBe('CATALOG_SUGGESTION_ALREADY_REVIEWED')
    expect(refusal(400, 'INVALID_CATALOG_SUGGESTION_CHOICE')).toBe('INVALID_CATALOG_SUGGESTION_CHOICE')
    expect(refusal(404, 'ENTITY_NOT_FOUND')).toBe('NOT_FOUND')
    expect(refusal(500, 'INTERNAL')).toBeNull()
    expect(catalogSuggestionRefusal(new Error('offline'))).toBeNull()
  })
})
