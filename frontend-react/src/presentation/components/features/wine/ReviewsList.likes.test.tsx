import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { ReviewsList } from './ReviewsList'

const state = vi.hoisted(() => ({
  toggle: vi.fn(),
  refetch: vi.fn(),
  addToast: vi.fn(),
  review: {
    id: 'review', reviewer: { id: 'author', displayName: 'Author' }, rating: 4,
    createdAt: new Date('2026-10-01'), updatedAt: new Date('2026-10-01'),
    likesCount: 3, commentsCount: 0, likedByCurrentUser: true,
  },
}))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ user: { id: 'reader' }, isAuthenticated: true, hasAnyRole: () => false }) }))
vi.mock('@hooks/useAuthReturnPath', () => ({ useAuthReturnPath: () => ({ currentLoginPath: '/login' }) }))
vi.mock('@hooks/useToast', () => ({ useToast: () => ({ addToast: state.addToast }) }))
vi.mock('@hooks/useConfirm', () => ({ useConfirm: () => ({ confirm: vi.fn() }) }))
vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (key: string, options?: { count?: number }) => (options?.count === undefined ? key : `${key}:${options.count}`), i18n: { language: 'es-AR' } }),
}))
vi.mock('@hooks/queries/wine/useReviews', () => ({
  useReviews: (id: string | undefined, _page: number, _size: number, filter: string) => ({
    isLoading: false,
    data: !id ? undefined : { reviews: filter === 'mine' ? [] : [state.review], pagination: { totalItems: 1, totalPages: 1 } },
    refetch: state.refetch,
  }),
}))
vi.mock('@hooks/queries/wine/useMyReviewStatus', () => ({ useMyReviewStatus: () => ({ data: { hasReview: false } }) }))
vi.mock('@hooks/queries/wine/useCreateReview', () => ({ useCreateReview: () => ({ mutateAsync: vi.fn() }) }))
vi.mock('@hooks/queries/wine/useUpdateReview', () => ({ useUpdateReview: () => ({ mutateAsync: vi.fn() }) }))
vi.mock('@hooks/queries/wine/useDeleteReview', () => ({ useDeleteReview: () => ({ mutateAsync: vi.fn() }) }))
vi.mock('@hooks/queries/wine/useToggleReviewLike', () => ({ useToggleReviewLike: () => ({ mutateAsync: state.toggle }) }))
vi.mock('./ReviewsComposer', () => ({ ReviewsComposer: () => null }))
vi.mock('../community/CommunityActions', () => ({ CommunityActions: () => null }))
vi.mock('../community/PublicationStatus', () => ({ PublicationStatus: () => null }))

beforeEach(() => {
  vi.clearAllMocks()
})

async function likeButton() {
  return screen.findByRole('button', { name: /^reviews\.likesLabel/ })
}

it('shows the like state the server settled on, even when it was changed elsewhere', async () => {
  // Others liked it meanwhile: the server answers the current state (not liked, 5 likes), not the optimistic guess.
  state.toggle.mockResolvedValue({ liked: false, likesCount: 5 })
  render(<MemoryRouter><ReviewsList wineId="w1" /></MemoryRouter>)
  fireEvent.click(await likeButton())

  expect(state.toggle).toHaveBeenCalledWith({ wineId: 'w1', reviewId: 'review', liked: true })
  await waitFor(() => expect(screen.getByRole('button', { name: 'reviews.likesLabel:5' })).toHaveAttribute('aria-pressed', 'false'))
  expect(state.addToast).not.toHaveBeenCalled()
})

it('reverts, explains and reloads the list when the review is gone', async () => {
  state.toggle.mockRejectedValue({ status: 404, code: 'REVIEW_NOT_FOUND' })
  render(<MemoryRouter><ReviewsList wineId="w1" /></MemoryRouter>)
  fireEvent.click(await likeButton())

  await waitFor(() => expect(state.addToast).toHaveBeenCalledWith({ type: 'error', message: 'reviews.likeGone' }))
  expect(state.refetch).toHaveBeenCalledOnce()
  expect(screen.getByRole('button', { name: 'reviews.likesLabel:3' })).toHaveAttribute('aria-pressed', 'true')
})

it('keeps the generic like error for other failures and leaves the list alone', async () => {
  state.toggle.mockRejectedValue({ status: 0, code: 'NETWORK_ERROR' })
  render(<MemoryRouter><ReviewsList wineId="w1" /></MemoryRouter>)
  fireEvent.click(await likeButton())

  await waitFor(() => expect(state.addToast).toHaveBeenCalledWith({ type: 'error', message: 'reviews.errorLike' }))
  expect(state.refetch).not.toHaveBeenCalled()
  expect(screen.getByRole('button', { name: 'reviews.likesLabel:3' })).toHaveAttribute('aria-pressed', 'true')
})
