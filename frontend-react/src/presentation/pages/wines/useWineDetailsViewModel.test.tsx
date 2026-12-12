import { act, renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useWineDetailsViewModel } from './useWineDetailsViewModel'

const mocks = vi.hoisted(() => ({
  toast: vi.fn(), quickAdd: vi.fn(), navigate: vi.fn(), refetch: vi.fn(), locationKey: 'previous',
  authenticated: true, hasReview: false, aiStatusEnabled: [] as boolean[], reviewStatusEnabled: [] as boolean[],
  query: { data: { id: 'w1', name: 'Gran Reserva', type: 'RED', description: '' } as unknown, isLoading: false, isError: false, error: null as unknown },
}))
vi.mock('react-router-dom', () => ({
  useParams: () => ({ id: 'w1' }),
  useNavigate: () => mocks.navigate,
  useLocation: () => ({ key: mocks.locationKey }),
  useSearchParams: () => [new URLSearchParams()],
}))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: 'es-AR' } }) }))
vi.mock('@hooks/queries/wine/useWine', () => ({
  useWine: () => ({ ...mocks.query, refetch: mocks.refetch }),
}))
vi.mock('@hooks/queries/wine/useAiProfileStatus', () => ({
  useAiProfileStatus: (_id: string, enabled = true) => { mocks.aiStatusEnabled.push(enabled); return { data: undefined } },
}))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ isAuthenticated: mocks.authenticated }) }))
vi.mock('@hooks/useAuthReturnPath', () => ({ useAuthReturnPath: () => ({ currentLoginPath: '/login?returnUrl=%2Fwines%2Fw1' }) }))
vi.mock('@hooks/queries/wine/useMyReviewStatus', () => ({
  useMyReviewStatus: (_id: string, enabled: boolean) => {
    mocks.reviewStatusEnabled.push(enabled)
    return { data: enabled ? { hasReview: mocks.hasReview } : undefined }
  },
}))
vi.mock('@hooks/queries/cellar/useCellar', () => ({ useCellar: () => ({ data: [] }) }))
vi.mock('@hooks/queries/wine/useCellarQuickAdd', () => ({ useCellarQuickAdd: () => ({ mutateAsync: mocks.quickAdd }) }))
vi.mock('@hooks/useShareLink', () => ({ useShareLink: () => vi.fn() }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: mocks.toast }) }))

beforeEach(() => {
  vi.clearAllMocks()
  mocks.locationKey = 'previous'
  mocks.authenticated = true
  mocks.hasReview = false
  mocks.aiStatusEnabled = []
  mocks.reviewStatusEnabled = []
  mocks.query = { data: { id: 'w1', name: 'Gran Reserva', type: 'RED', description: '' }, isLoading: false, isError: false, error: null }
})

describe('wine details', () => {
  it('confirms that the wine was added to the cellar', async () => {
    mocks.quickAdd.mockResolvedValue({})
    const { result } = renderHook(useWineDetailsViewModel)
    await act(() => result.current.confirmAddToCellar())
    expect(mocks.quickAdd).toHaveBeenCalledWith({ wineId: 'w1', rating: null, purchasePrice: null, notes: null, vintage: null })
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'success', message: 'cellar.addSuccess' })
  })

  it('adds the wine with the vintage chosen in the form and resets it afterwards', async () => {
    mocks.quickAdd.mockResolvedValue({})
    const { result } = renderHook(useWineDetailsViewModel)
    act(() => result.current.setCellarForm((form) => ({ ...form, rating: 4, vintage: 2018 })))
    await act(() => result.current.confirmAddToCellar())
    expect(mocks.quickAdd).toHaveBeenCalledWith({ wineId: 'w1', rating: 4, purchasePrice: null, notes: null, vintage: 2018 })
    expect(result.current.cellarForm).toEqual({ rating: null, purchasePrice: null, notes: '', vintage: null })
  })

  it('keeps the generic error when adding fails', async () => {
    mocks.quickAdd.mockRejectedValue(new Error('down'))
    const { result } = renderHook(useWineDetailsViewModel)
    await act(() => result.current.confirmAddToCellar())
    expect(mocks.toast).toHaveBeenCalledWith({ type: 'error', message: 'errors.generic' })
  })

  it('translates the wine type for the hero pill', () => {
    const { result } = renderHook(useWineDetailsViewModel)
    expect(result.current.typeLabel).toBe('wines.types.red')
  })
})

describe('wine details loading failures', () => {
  it('offers a retry for a network or server failure', () => {
    mocks.query = { data: undefined, isLoading: false, isError: true, error: { status: 0, code: 'NETWORK_ERROR', message: 'Network Error' } }
    const { result } = renderHook(useWineDetailsViewModel)
    expect(result.current.loadFailed).toBe(true)
    result.current.retry()
    expect(mocks.refetch).toHaveBeenCalledOnce()
  })

  it('keeps the not-found state for a real 404', () => {
    mocks.query = { data: undefined, isLoading: false, isError: true, error: { status: 404, code: 'NOT_FOUND', message: 'Resource not found' } }
    const { result } = renderHook(useWineDetailsViewModel)
    expect(result.current.loadFailed).toBe(false)
    expect(result.current.wine).toBeFalsy()
  })

  it('shows not found for a malformed id the server refused, without a retry', () => {
    mocks.query = { data: undefined, isLoading: false, isError: true, error: { status: 400, code: 'INVALID_REQUEST', message: 'Bad id' } }
    const { result } = renderHook(useWineDetailsViewModel)
    expect(result.current.loadFailed).toBe(false)
    expect(result.current.wine).toBeFalsy()
  })

  it('asks for the AI profile status and the own review only once the wine exists', () => {
    mocks.query = { data: undefined, isLoading: false, isError: true, error: { status: 404, code: 'NOT_FOUND', message: 'Resource not found' } }
    renderHook(useWineDetailsViewModel)
    expect(mocks.aiStatusEnabled.every((enabled) => !enabled)).toBe(true)
    expect(mocks.reviewStatusEnabled.every((enabled) => !enabled)).toBe(true)
  })

  it('still asks for both once the wine loaded', () => {
    renderHook(useWineDetailsViewModel)
    expect(mocks.aiStatusEnabled.at(-1)).toBe(true)
    expect(mocks.reviewStatusEnabled.at(-1)).toBe(true)
  })
})

describe('wine details back', () => {
  it('goes to the wine list when the page was opened directly', () => {
    mocks.locationKey = 'default'
    const { result } = renderHook(useWineDetailsViewModel)
    result.current.goBack()
    expect(mocks.navigate).toHaveBeenCalledWith('/wines', { replace: true })
  })

  it('keeps going back in history otherwise', () => {
    const { result } = renderHook(useWineDetailsViewModel)
    result.current.goBack()
    expect(mocks.navigate).toHaveBeenCalledWith(-1)
  })
})

describe('wine details write-review shortcut', () => {
  const attachReviewsSection = (result: { current: ReturnType<typeof useWineDetailsViewModel> }) => {
    const scrollIntoView = vi.fn()
    ;(result.current.reviewsSectionRef as { current: unknown }).current = { scrollIntoView }
    return scrollIntoView
  }

  it('glides to the reviews card and asks it to open the form', () => {
    const { result } = renderHook(useWineDetailsViewModel)
    const scrollIntoView = attachReviewsSection(result)
    expect(result.current.hasOwnReview).toBe(false)
    expect(result.current.reviewRequest).toBe(0)
    act(() => result.current.openReviews())
    expect(scrollIntoView).toHaveBeenCalledWith({ behavior: 'smooth', block: 'start' })
    expect(result.current.reviewRequest).toBe(1)
    expect(result.current.pinOwnReview).toBe(false)
    expect(mocks.navigate).not.toHaveBeenCalled()
  })

  it('takes a reader who already reviewed the wine to their own review', () => {
    mocks.hasReview = true
    const { result } = renderHook(useWineDetailsViewModel)
    attachReviewsSection(result)
    expect(result.current.hasOwnReview).toBe(true)
    act(() => result.current.openReviews())
    expect(result.current.pinOwnReview).toBe(true)
    expect(result.current.reviewRequest).toBe(1)
  })

  it('sends a signed-out visitor to log in and back to this wine', () => {
    mocks.authenticated = false
    mocks.hasReview = true
    const { result } = renderHook(useWineDetailsViewModel)
    const scrollIntoView = attachReviewsSection(result)
    expect(result.current.hasOwnReview).toBe(false)
    act(() => result.current.openReviews())
    expect(mocks.navigate).toHaveBeenCalledWith('/login?returnUrl=%2Fwines%2Fw1')
    expect(scrollIntoView).not.toHaveBeenCalled()
    expect(result.current.reviewRequest).toBe(0)
  })
})

describe('localized wine facts', () => {
  it('shows stored allergen codes and words in the interface language and keeps unknown ones', () => {
    mocks.query = { data: { id: 'w1', name: 'Gran Reserva', type: 'RED', description: '', allergens: ['SULFITES', 'Huevo', 'Avellanas'] }, isLoading: false, isError: false, error: null }
    const { result } = renderHook(() => useWineDetailsViewModel())
    expect(result.current.allergenLabels).toEqual(['admin.wines.allergens.SULFITES', 'admin.wines.allergens.EGG', 'Avellanas'])
  })

  it('formats the alcohol with the interface decimal separator, like the rating', () => {
    mocks.query = { data: { id: 'w1', name: 'Gran Reserva', type: 'RED', description: '', alcoholContent: 14.5 }, isLoading: false, isError: false, error: null }
    const { result } = renderHook(() => useWineDetailsViewModel())
    expect(result.current.alcoholLabel).toBe('14,5%')
    expect(result.current.allergenLabels).toEqual([])
  })

  it('shows the grapes with their percents from the composition', () => {
    mocks.query = { data: {
      id: 'w1', name: 'Red Blend', type: 'RED', description: '', grapeVarieties: ['Merlot', 'Pinot Noir'],
      grapeComposition: [{ grape: 'Merlot', percent: 70 }, { grape: 'Pinot Noir', percent: 30 }],
    }, isLoading: false, isError: false, error: null }
    const { result } = renderHook(() => useWineDetailsViewModel())
    expect(result.current.grapeLabels).toEqual(['70% Merlot', '30% Pinot Noir'])
  })

  it('keeps showing the grape names when the wine has no composition', () => {
    mocks.query = { data: { id: 'w1', name: 'Malbec', type: 'RED', description: '', grapeVarieties: ['Malbec', 'Syrah'], grapeComposition: null }, isLoading: false, isError: false, error: null }
    const { result } = renderHook(() => useWineDetailsViewModel())
    expect(result.current.grapeLabels).toEqual(['Malbec', 'Syrah'])
  })

  it('formats the vineyard altitude as a range, or one value when both bounds match', () => {
    mocks.query = { data: { id: 'w1', name: 'Altura', type: 'RED', description: '', vineyardAltitudeMinMeters: 1100, vineyardAltitudeMaxMeters: 1300 }, isLoading: false, isError: false, error: null }
    const { result, rerender } = renderHook(() => useWineDetailsViewModel())
    expect(result.current.altitudeLabel).toBe('1.100–1.300 m')
    mocks.query = { data: { id: 'w1', name: 'Altura', type: 'RED', description: '', vineyardAltitudeMinMeters: 1200, vineyardAltitudeMaxMeters: 1200 }, isLoading: false, isError: false, error: null }
    rerender()
    expect(result.current.altitudeLabel).toBe('1.200 m')
  })

  it('has no altitude label and no grapes when the wine has neither', () => {
    const { result } = renderHook(() => useWineDetailsViewModel())
    expect(result.current.altitudeLabel).toBeNull()
    expect(result.current.grapeLabels).toEqual([])
  })

  it('has no alcohol label when the wine has none', () => {
    const { result } = renderHook(() => useWineDetailsViewModel())
    expect(result.current.alcoholLabel).toBeNull()
  })
})
