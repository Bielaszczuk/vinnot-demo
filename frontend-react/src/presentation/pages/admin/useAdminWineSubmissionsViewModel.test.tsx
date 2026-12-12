import { act, renderHook } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { AdminWine } from '@domain/admin/admin.types'
import { useAdminWineSubmissionsViewModel } from './useAdminWineSubmissionsViewModel'

const mocks = vi.hoisted(() => ({ toast: vi.fn(), decide: vi.fn(), detail: { imageAvailable: true } as Record<string, unknown> | undefined }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))
vi.mock('@hooks/queries/admin/useAdminSubmissionImage', () => ({ useAdminSubmissionImage: () => ({ url: null }) }))
vi.mock('@hooks/queries/admin/useAdminWineSubmissions', () => ({
  useAdminWineSubmissions: () => ({ data: { items: [], totalItems: 0 }, isLoading: false, isError: false, refetch: vi.fn() }),
  useAdminWineSubmission: () => ({ data: mocks.detail, isLoading: false, isError: false, refetch: vi.fn() }),
}))
vi.mock('@hooks/queries/admin/useAdminWineSubmissionMutations', () => ({
  useDecideAdminWineSubmission: () => ({ mutateAsync: mocks.decide, isPending: false }),
}))

const NO_OVERRIDES = {
  targetWineId: undefined, wineName: undefined, wineryName: undefined, wineType: undefined,
  vintage: undefined, grapes: undefined, country: undefined, region: undefined, alcoholContent: undefined,
}
const targetWine = { id: 'wine-9', name: 'Gran Reserva', wineryName: 'Catena Zapata', vintage: 2019 } as AdminWine

function open() {
  const hook = renderHook(useAdminWineSubmissionsViewModel, { wrapper: MemoryRouter })
  act(() => hook.result.current.selectSubmission('submission-1'))
  return hook
}

describe('wine submission decision reasons', () => {
  beforeEach(() => { vi.clearAllMocks(); mocks.decide.mockResolvedValue(undefined); mocks.detail = { imageAvailable: true } })

  it('never offers or preselects a photo reason for a submission without a photo', () => {
    mocks.detail = { imageAvailable: false }
    const { result } = open()
    expect(result.current.decisionReasons).toEqual(['NEW_TO_CATALOG', 'OTHER'])
    expect(result.current.reasonCode).toBe('NEW_TO_CATALOG')
    act(() => result.current.setDecision('REJECT'))
    expect(result.current.decisionReasons).toEqual(['DUPLICATE_SUBMISSION', 'INAPPROPRIATE', 'OTHER'])
    expect(result.current.reasonCode).toBe('DUPLICATE_SUBMISSION')
    act(() => result.current.setDecision('REQUEST_CORRECTIONS'))
    expect(result.current.decisionReasons).toEqual(['MISSING_DETAILS', 'OTHER'])
    expect(result.current.reasonCode).toBe('MISSING_DETAILS')
  })

  it('preselects the first preset of each decision and sends its code, never translated text', async () => {
    const { result } = open()
    expect(result.current.decisionReasons).toEqual(['VERIFIED_LABEL', 'NEW_TO_CATALOG', 'OTHER'])
    expect(result.current.reasonCode).toBe('VERIFIED_LABEL')
    act(() => result.current.setDecision('REJECT'))
    expect(result.current.decisionReasons).toEqual(['NOT_A_WINE', 'DUPLICATE_SUBMISSION', 'INAPPROPRIATE', 'OTHER'])
    expect(result.current.reasonCode).toBe('NOT_A_WINE')
    act(() => result.current.setReasonCode('INAPPROPRIATE'))
    await act(() => result.current.submitDecision())
    expect(mocks.decide).toHaveBeenCalledWith({
      id: 'submission-1',
      input: { decision: 'REJECT', reasonCode: 'INAPPROPRIATE', ...NO_OVERRIDES },
    })
  })

  it('sends Other without a note when nothing was typed', async () => {
    const { result } = open()
    act(() => { result.current.setReasonCode('OTHER'); result.current.setReasonNote('   ') })
    await act(() => result.current.submitDecision())
    expect(mocks.decide.mock.calls[0]![0].input).toEqual({ decision: 'APPROVE_NEW', reasonCode: 'OTHER', ...NO_OVERRIDES })
  })

  it('marks the reason picker when the backend refuses the reason code', async () => {
    mocks.decide.mockRejectedValueOnce({ status: 400, code: 'E1001', message: 'Invalid', details: [{ field: 'reasonCode', message: 'unknown' }] })
    const { result } = open()
    await act(() => result.current.submitDecision())
    expect(result.current.errors).toEqual({ reason: 'admin.submissions.errors.reasonInvalid' })
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'admin.submissions.errors.reasonInvalid' })
    act(() => result.current.setReasonCode('NEW_TO_CATALOG'))
    expect(result.current.errors).toEqual({})
  })

  it('caps the note of Other at the 500 characters the backend accepts', async () => {
    const { result } = open()
    act(() => { result.current.setReasonCode('OTHER'); result.current.setReasonNote('x'.repeat(520)) })
    await act(() => result.current.submitDecision())
    expect(mocks.decide.mock.calls[0]![0].input.note).toHaveLength(500)
  })

  it('resets the preset and drops the note when the decision changes', () => {
    const { result } = open()
    act(() => { result.current.setReasonCode('OTHER'); result.current.setReasonNote('Draft') })
    act(() => result.current.setDecision('REQUEST_CORRECTIONS'))
    expect(result.current.reasonCode).toBe('LABEL_UNREADABLE')
    expect(result.current.reasonNote).toBe('')
  })

  it('keeps the previous payload for an approval with a typed reason and typed corrections', async () => {
    const { result } = open()
    act(() => {
      result.current.setReasonCode('OTHER')
      result.current.setReasonNote('  Verified label  ')
      result.current.setCatalogOverride('wineName', ' Reserva ')
      result.current.setCatalogOverride('wineryName', 'Catena Zapata')
      result.current.setCatalogOverride('wineType', 'RED')
      result.current.setCatalogOverride('vintage', '2019')
      result.current.setCatalogOverride('grapes', ['Malbec', 'Cabernet Franc'])
      result.current.setCatalogOverride('country', 'Argentina')
      result.current.setCatalogOverride('region', 'Mendoza')
      result.current.setCatalogOverride('alcoholContent', '14.5')
    })
    await act(() => result.current.submitDecision())
    expect(mocks.decide).toHaveBeenCalledWith({
      id: 'submission-1',
      input: {
        decision: 'APPROVE_NEW', reasonCode: 'OTHER', note: 'Verified label', targetWineId: undefined,
        wineName: 'Reserva', wineryName: 'Catena Zapata', wineType: 'RED', vintage: 2019,
        grapes: ['Malbec', 'Cabernet Franc'], country: 'Argentina', region: 'Mendoza', alcoholContent: 14.5,
      },
    })
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'success', message: 'admin.submissions.decisionSaved' })
    expect(result.current.selectedId).toBeUndefined()
  })
})

describe('wine submission typed corrections', () => {
  beforeEach(() => { vi.clearAllMocks(); mocks.decide.mockResolvedValue(undefined) })

  it('accepts a comma as the decimal separator for the alcohol content', async () => {
    const { result } = open()
    act(() => result.current.setCatalogOverride('alcoholContent', '13,5'))
    await act(() => result.current.submitDecision())
    expect(mocks.decide.mock.calls[0]![0].input.alcoholContent).toBe(13.5)
  })

  it.each(['abc', '101', '-1'])('flags an alcohol content outside 0-100 instead of dropping it (%s)', async (value) => {
    const { result } = open()
    act(() => result.current.setCatalogOverride('alcoholContent', value))
    await act(() => result.current.submitDecision())
    expect(mocks.decide).not.toHaveBeenCalled()
    expect(result.current.errors).toEqual({ alcoholContent: 'admin.submissions.errors.alcoholRange' })
  })

  it.each(['REQUEST_CORRECTIONS', 'REJECT'] as const)(
    'ignores an invalid approval correction once the decision switches to %s',
    async (decision) => {
      const { result } = open()
      act(() => result.current.setCatalogOverride('alcoholContent', 'abc'))
      await act(() => result.current.submitDecision())
      expect(result.current.errors).toEqual({ alcoholContent: 'admin.submissions.errors.alcoholRange' })
      act(() => result.current.setDecision(decision))
      await act(() => result.current.submitDecision())
      expect(result.current.errors).toEqual({})
      expect(mocks.decide).toHaveBeenCalledTimes(1)
      expect(mocks.decide.mock.calls[0]![0].input).toEqual({
        decision, reasonCode: result.current.reasonCode, ...NO_OVERRIDES,
      })
    },
  )
})

describe('wine submission merge target', () => {
  beforeEach(() => { vi.clearAllMocks(); mocks.decide.mockResolvedValue(undefined) })

  it('requires a wine picked from the catalog before merging', async () => {
    const { result } = open()
    act(() => result.current.setDecision('MERGE_EXISTING'))
    await act(() => result.current.submitDecision())
    expect(mocks.decide).not.toHaveBeenCalled()
    expect(result.current.errors).toEqual({ targetWine: 'admin.submissions.errors.targetWineRequired' })
    act(() => result.current.setTargetWine(targetWine))
    expect(result.current.errors).toEqual({})
  })

  it('keeps the previous merge payload with the picked wine id', async () => {
    const { result } = open()
    act(() => result.current.setDecision('MERGE_EXISTING'))
    act(() => {
      result.current.setTargetWine(targetWine)
      result.current.setReasonCode('OTHER')
      result.current.setReasonNote('Same wine')
    })
    expect(result.current.targetWine).toBe(targetWine)
    await act(() => result.current.submitDecision())
    expect(mocks.decide).toHaveBeenCalledWith({
      id: 'submission-1',
      input: { ...NO_OVERRIDES, decision: 'MERGE_EXISTING', reasonCode: 'OTHER', note: 'Same wine', targetWineId: 'wine-9' },
    })
  })

  it('forgets the picked wine when another submission opens', () => {
    const { result } = open()
    act(() => { result.current.setDecision('MERGE_EXISTING'); result.current.setTargetWine(targetWine) })
    act(() => result.current.selectSubmission('submission-2'))
    expect(result.current.decision).toBe('APPROVE_NEW')
    expect(result.current.targetWine).toBeNull()
  })
})

describe('wine submission saving', () => {
  beforeEach(() => vi.clearAllMocks())

  it('sends one decision even when apply is pressed twice while saving', async () => {
    let finish: () => void = () => {}
    mocks.decide.mockReturnValue(new Promise<void>((resolve) => { finish = resolve }))
    const { result } = open()
    let first: Promise<void> = Promise.resolve()
    act(() => { first = result.current.submitDecision(); void result.current.submitDecision() })
    await act(async () => { finish(); await first })
    expect(mocks.decide).toHaveBeenCalledTimes(1)
  })

  it.each([
    ['SUBMISSION_CATALOG_DATA_INCOMPLETE', 422, 'admin.submissions.errors.catalogIncomplete'],
    ['SUBMISSION_IMAGE_REQUIRED', 422, 'admin.submissions.errors.imageRequired'],
    ['INVALID_SUBMISSION_TRANSITION', 422, 'admin.submissions.errors.alreadyReviewed'],
    ['NOT_FOUND', 404, 'admin.submissions.errors.notFound'],
    ['NETWORK_ERROR', 0, 'errors.api.network'],
    ['SOMETHING_ELSE', 500, 'admin.submissions.decisionError'],
  ])('explains the backend error %s and keeps the dialog open', async (code, status, message) => {
    mocks.decide.mockRejectedValue({ status, code, message: 'backend text' })
    const { result } = open()
    await act(() => result.current.submitDecision())
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message })
    expect(result.current.selectedId).toBe('submission-1')
  })
})
