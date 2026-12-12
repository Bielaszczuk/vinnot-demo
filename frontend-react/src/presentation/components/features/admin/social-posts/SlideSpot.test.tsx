import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { SlideSpot } from './SlideSpot'

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
afterEach(cleanup)

const NAME = 'admin.socialPosts.design.spots.barrel'

it('draws a neutral placeholder named after the spot when it has no art', () => {
  const { container } = render(<SlideSpot code="barrel" art={{}} />)
  const spot = screen.getByRole('img', { name: NAME })
  expect(spot.tagName).toBe('SPAN')
  expect(spot).toHaveAttribute('data-spot', 'barrel')
  expect(spot).toHaveTextContent(NAME)
  expect(container.querySelector('img')).toBeNull()
})

it('keeps the placeholder while the art loads, then shows the art as decoration of the named spot', () => {
  const { container } = render(<SlideSpot code="barrel" art={{ barrel: '/spots/barrel.webp' }} />)
  const spot = screen.getByRole('img', { name: NAME })
  const art = container.querySelector('img')!
  expect(art).toHaveAttribute('src', '/spots/barrel.webp')
  expect(art).toHaveAttribute('alt', '')
  expect(art).toHaveAttribute('loading', 'lazy')
  expect(art).toHaveClass('opacity-0')
  expect(spot).toHaveTextContent(NAME)

  fireEvent.load(art)

  expect(art).toHaveClass('opacity-100')
  expect(spot).toHaveTextContent('')
  expect(spot).not.toHaveClass('border-dashed')
})

it('keeps the placeholder when the art fails to load', () => {
  const { container } = render(<SlideSpot code="barrel" art={{ barrel: '/spots/barrel.webp' }} />)
  fireEvent.error(container.querySelector('img')!)
  expect(screen.getByRole('img', { name: NAME })).toHaveTextContent(NAME)
})

it('uses the registered spot library by default', () => {
  const { container } = render(<SlideSpot code="barrel" />)
  expect(container.querySelector('img')?.getAttribute('src')).toMatch(/\/barrel\.webp$/)
})
