import { render, screen } from '@testing-library/react'
import { expect, it } from 'vitest'
import { illustrations } from '@shared/illustrations'
import { EmptyState } from './EmptyState'

it('shows a decorative illustration at full size by default', () => {
  const { container } = render(<EmptyState title="Empty" illustration="noWines" />)
  const image = screen.getByRole('presentation')
  expect(image).toHaveAttribute('src', illustrations.noWines)
  expect(image).toHaveAttribute('alt', '')
  expect(image.className).toContain('h-40')
  expect((container.firstChild as HTMLElement).className).toContain('py-12')
})

it('keeps a compact block near its text-only footprint', () => {
  const { container } = render(<EmptyState title="Empty" illustration="noWines" compact />)
  expect(screen.getByRole('presentation').className).toContain('h-20')
  expect((container.firstChild as HTMLElement).className).toContain('py-6')
  expect(screen.getByRole('heading', { name: 'Empty' }).className).toContain('text-base')
})
