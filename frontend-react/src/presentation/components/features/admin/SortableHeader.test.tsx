import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { SortableHeader } from './SortableHeader'

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (key: string, options?: { column?: string }) => `${key}:${options?.column}` }),
}))
afterEach(cleanup)

function renderHeader(sort?: { sortBy: 'name' | 'createdAt'; sortDirection: 'asc' | 'desc' }) {
  const onSort = vi.fn()
  render(
    <table><thead><tr>
      <SortableHeader label="Name" sortKey="name" sort={sort} onSort={onSort} className="px-5 text-right" />
    </tr></thead></table>,
  )
  return { onSort, header: screen.getByRole('columnheader'), button: screen.getByRole('button', { name: 'Name' }) }
}

describe('SortableHeader', () => {
  it('shows an unsorted column as a button with aria-sort none', () => {
    const { header, button } = renderHeader()
    expect(header).toHaveAttribute('aria-sort', 'none')
    expect(header).toHaveClass('px-5', 'text-right')
    expect(button).toHaveAttribute('type', 'button')
    expect(button).toHaveAttribute('title', 'admin.sort.by:Name')
    expect(button.querySelector('[data-sort-icon="none"]')).not.toBeNull()
  })

  it('marks the active column ascending or descending with its arrow', () => {
    const ascending = renderHeader({ sortBy: 'name', sortDirection: 'asc' })
    expect(ascending.header).toHaveAttribute('aria-sort', 'ascending')
    expect(ascending.button.querySelector('[data-sort-icon="asc"]')).not.toBeNull()
    cleanup()
    const descending = renderHeader({ sortBy: 'name', sortDirection: 'desc' })
    expect(descending.header).toHaveAttribute('aria-sort', 'descending')
    expect(descending.button.querySelector('[data-sort-icon="desc"]')).not.toBeNull()
  })

  it('stays unsorted while another column is active', () => {
    const { header } = renderHeader({ sortBy: 'createdAt', sortDirection: 'desc' })
    expect(header).toHaveAttribute('aria-sort', 'none')
  })

  it('asks to sort by its column when clicked', () => {
    const { onSort, button } = renderHeader()
    fireEvent.click(button)
    expect(onSort).toHaveBeenCalledWith('name')
  })
})
