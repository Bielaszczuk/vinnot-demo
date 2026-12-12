import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { illustrations } from '@shared/illustrations'
import { ConfirmEmailChangePage } from '@pages/public/ConfirmEmailChangePage'
import { AuthActionLayout } from './AuthActionLayout'

vi.mock('@pages/public/useAccountActionViewModels', () => ({
  useConfirmEmailChangeViewModel: () => ({ t: (key: string) => key, status: 'loading', message: null }),
}))

it('shows an optional decorative illustration above the heading', () => {
  render(<MemoryRouter><AuthActionLayout title="Title" description="Text" illustration="emailLetter">body</AuthActionLayout></MemoryRouter>)
  const art = screen.getByRole('presentation')
  expect(art).toHaveAttribute('src', illustrations.emailLetter)
  expect(art).toHaveAttribute('alt', '')
  expect(art).toHaveAttribute('width', '112')
  expect(screen.getByRole('heading', { level: 1, name: 'Title' })).toBeInTheDocument()
})

it('keeps the plain layout when no illustration is given', () => {
  render(<MemoryRouter><AuthActionLayout title="Title" description="Text">body</AuthActionLayout></MemoryRouter>)
  expect(screen.queryByRole('presentation')).toBeNull()
})

it('shows the letter illustration on the email change confirmation', () => {
  render(<MemoryRouter><ConfirmEmailChangePage /></MemoryRouter>)
  expect(screen.getByRole('presentation')).toHaveAttribute('src', illustrations.emailLetter)
})
