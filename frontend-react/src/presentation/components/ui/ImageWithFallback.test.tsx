import { fireEvent, render, screen } from '@testing-library/react'
import { expect, it } from 'vitest'
import { ImageWithFallback } from './ImageWithFallback'

it('replaces a missing or broken picture with a placeholder that has no words in any language', () => {
  const { container } = render(<ImageWithFallback src="https://cdn.example/broken.jpg" alt="Avatar" />)
  fireEvent.error(screen.getByRole('img', { name: 'Avatar' }))
  const source = screen.getByRole('img', { name: 'Avatar' }).getAttribute('src')!
  expect(source.startsWith('data:image/svg+xml;base64,')).toBe(true)
  const svg = atob(source.split(',')[1]!)
  expect(svg).not.toContain('<text')
  expect(svg).not.toContain('No image')
  expect(container.querySelector('img')).not.toBeNull()
})
