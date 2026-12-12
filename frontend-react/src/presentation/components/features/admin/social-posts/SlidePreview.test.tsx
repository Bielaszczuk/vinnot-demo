import { cleanup, render, screen, within } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { SlidePreview } from './SlidePreview'

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (key: string, options?: Record<string, unknown>) => (options ? `${key} ${JSON.stringify(options)}` : key) }),
}))
afterEach(cleanup)

it('renders the hook card followed by every slide with its title and body', () => {
  render(<SlidePreview hook="¿Sabías que el Malbec es francés?" slides={[
    { title: 'Origen', body: 'Nació en Cahors.' },
    { title: 'Llegada', body: 'Llegó en 1853.' },
    { title: 'Hoy', body: 'Mendoza lo adoptó.' },
  ]} />)
  const list = within(screen.getByRole('list', { name: 'admin.socialPosts.detail.preview' }))
  const cards = list.getAllByRole('listitem')
  expect(cards).toHaveLength(4)
  expect(cards[0]).toHaveTextContent('¿Sabías que el Malbec es francés?')
  expect(cards[1]).toHaveTextContent('admin.socialPosts.detail.slide {"index":1}')
  expect(cards[1]).toHaveTextContent('Origen')
  expect(cards[1]).toHaveTextContent('Nació en Cahors.')
  expect(cards[3]).toHaveTextContent('admin.socialPosts.detail.slide {"index":3}')
  expect(cards[3]).toHaveTextContent('Mendoza lo adoptó.')
  expect(screen.getByText('Origen')).toHaveStyle({ fontFamily: "'Playfair Display', Georgia, serif" })
  expect(screen.getByText('admin.socialPosts.detail.previewHelp')).toBeInTheDocument()
})

it('shows the spots of a designed slide by name and its chart, and a plain slide without them', () => {
  render(<SlidePreview hook="Suelos" slides={[
    { title: 'Arcilla', body: 'Guarda agua.', design: { layout: 'VERSUS', spot: 'soil-clay', versusSpot: 'soil-slate', chart: {
      kind: 'BARS', from: 'Poca', to: 'Mucha', rows: [{ label: 'Agua', value: 4, versus: 2 }],
    } } },
    { title: 'Escala', body: 'Del ligero al intenso.', design: { layout: 'CHART', spot: null, versusSpot: null, chart: {
      kind: 'SCALE', from: null, to: null, rows: [{ label: 'Cuerpo', value: 5, versus: null }],
    } } },
    { title: 'Puntos', body: 'Taninos.', design: { layout: 'CHART', spot: 'grape-malbec', versusSpot: null, chart: {
      kind: 'DOTS', from: null, to: null, rows: [{ label: 'Taninos', value: 2, versus: null }],
    } } },
    { title: 'Plana', body: 'Sin diseño.', design: null },
  ]} />)
  const cards = within(screen.getByRole('list', { name: 'admin.socialPosts.detail.preview' })).getAllByRole('listitem', { name: undefined })
  expect(screen.getByRole('img', { name: 'admin.socialPosts.design.spots.soil-clay' })).toHaveAttribute('data-spot', 'soil-clay')
  expect(screen.getByRole('img', { name: 'admin.socialPosts.design.spots.soil-slate' })).toBeInTheDocument()
  expect(screen.getByRole('img', { name: 'admin.socialPosts.design.spots.grape-malbec' })).toBeInTheDocument()
  expect(screen.getByText('Poca')).toBeInTheDocument()
  expect(screen.getByLabelText('Agua: admin.socialPosts.design.chartValue {"value":4,"max":5} / admin.socialPosts.design.chartValue {"value":2,"max":5}')).toBeInTheDocument()
  expect(screen.getByLabelText('Cuerpo: admin.socialPosts.design.chartValue {"value":5,"max":5}').closest('[data-chart]')).toHaveAttribute('data-chart', 'SCALE')
  expect(screen.getByLabelText('Taninos: admin.socialPosts.design.chartValue {"value":2,"max":5}').closest('[data-chart]')).toHaveAttribute('data-chart', 'DOTS')
  expect(cards.length).toBeGreaterThan(4)
  expect(screen.getAllByRole('img')).toHaveLength(3)
})
