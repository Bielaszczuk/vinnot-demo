import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { expect, it } from 'vitest'
import { illustrations } from '@shared/illustrations'
import { AdminWinesTable } from './AdminWinesTable'

it('shows the compact wine illustration when no wine matches', () => {
  const props = { t: (key: string) => key, wines: [], isLoading: false, isAdmin: true, page: 0, totalPages: 0, totalItems: 0 } as unknown as Parameters<typeof AdminWinesTable>[0]
  render(<MemoryRouter><AdminWinesTable {...props} /></MemoryRouter>)
  const heading = screen.getByRole('heading', { name: 'admin.wines.noWines' })
  expect(heading.parentElement?.querySelector('img')).toHaveAttribute('src', illustrations.noWines)
})
