import { fireEvent, render, screen } from '@testing-library/react'
import { expect, it, vi } from 'vitest'
import { illustrations } from '@shared/illustrations'
import { WineCompareSelectionCard } from './WineCompareSelectionCard'

const t = (key: string) => key

it.each([['A', 'compare.selectFirstWine'], ['B', 'compare.selectSecondWine']] as const)(
  'invites a choice in empty slot %s with the empty-glass illustration',
  (variant, text) => {
    const onOpenSearch = vi.fn()
    render(<WineCompareSelectionCard variant={variant} wine={undefined} t={t} onOpenSearch={onOpenSearch} onOpenWineDetails={vi.fn()} />)
    const art = screen.getByRole('presentation')
    expect(art).toHaveAttribute('src', illustrations.noWines)
    expect(art).toHaveAttribute('alt', '')
    expect(screen.getByText(text)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'compare.selectWine' }))
    expect(onOpenSearch).toHaveBeenCalledTimes(1)
  },
)

it('keeps the second slot disabled until the first wine is chosen', () => {
  render(<WineCompareSelectionCard variant="B" wine={undefined} t={t} disabled onOpenSearch={vi.fn()} onOpenWineDetails={vi.fn()} />)
  expect(screen.getByRole('button', { name: 'compare.selectWine' })).toBeDisabled()
})
