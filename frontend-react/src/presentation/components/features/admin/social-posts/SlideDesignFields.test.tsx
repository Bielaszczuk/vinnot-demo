import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { SlideDesign } from '@domain/admin/socialSlide'
import { SlideDesignFields } from './SlideDesignFields'

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (key: string, options?: Record<string, unknown>) => (options ? `${key} ${JSON.stringify(options)}` : key) }),
}))
afterEach(cleanup)

const onChange = vi.fn()
const chart: SlideDesign = {
  layout: 'CHART', spot: 'soil-clay', versusSpot: null,
  chart: { kind: 'DOTS', from: null, to: null, rows: [{ label: 'Cuerpo', value: 4, versus: null }] },
}
const versus: SlideDesign = {
  layout: 'VERSUS', spot: 'glass-white', versusSpot: 'glass-red',
  chart: { kind: 'BARS', from: null, to: null, rows: [{ label: 'Taninos', value: 1, versus: 5 }, { label: 'Acidez', value: 4, versus: 3 }] },
}

describe('slide design fields', () => {
  beforeEach(() => vi.clearAllMocks())

  it('offers only the layout on a plain slide and starts the chosen layout', () => {
    render(<SlideDesignFields index={0} design={null} onChange={onChange} />)
    const layout = screen.getByLabelText('admin.socialPosts.design.layout')
    expect(within(layout).getAllByRole('option').map((option) => option.textContent)).toEqual([
      'admin.socialPosts.design.layouts.NONE', 'admin.socialPosts.design.layouts.SPOT',
      'admin.socialPosts.design.layouts.CHART', 'admin.socialPosts.design.layouts.VERSUS',
    ])
    expect(screen.queryByLabelText('admin.socialPosts.design.spot')).not.toBeInTheDocument()
    fireEvent.change(layout, { target: { value: 'CHART' } })
    expect(onChange).toHaveBeenCalledWith({
      layout: 'CHART', spot: null, versusSpot: null, chart: { kind: 'DOTS', from: null, to: null, rows: [{ label: '', value: 3, versus: null }] },
    })
  })

  it('marks both spots of a comparison as required until each one is chosen', () => {
    const { rerender } = render(<SlideDesignFields index={2} design={{ ...versus, spot: null, versusSpot: null }} onChange={onChange} />)
    for (const label of ['admin.socialPosts.design.spotA', 'admin.socialPosts.design.spotB']) {
      const field = screen.getByLabelText(label)
      expect(field).toHaveAttribute('aria-invalid', 'true')
      expect(document.getElementById(field.getAttribute('aria-describedby')!)).toHaveTextContent('admin.socialPosts.design.spotRequired')
    }
    rerender(<SlideDesignFields index={2} design={versus} onChange={onChange} />)
    expect(screen.getByLabelText('admin.socialPosts.design.spotA')).not.toHaveAttribute('aria-invalid')
    expect(screen.queryByText('admin.socialPosts.design.spotRequired')).toBeNull()
  })

  it('picks a spot from the 40-spot catalog, or none, and goes back to the plain card', () => {
    render(<SlideDesignFields index={1} design={chart} onChange={onChange} />)
    const spot = screen.getByLabelText('admin.socialPosts.design.spot')
    expect(within(spot).getAllByRole('option')).toHaveLength(41)
    fireEvent.change(spot, { target: { value: 'rain' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, spot: 'rain' })
    fireEvent.change(spot, { target: { value: '' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, spot: null })
    fireEvent.change(screen.getByLabelText('admin.socialPosts.design.layout'), { target: { value: '' } })
    expect(onChange).toHaveBeenLastCalledWith(null)
  })

  it('edits the chart kind, its ends and its rows, up to five and at least one', () => {
    render(<SlideDesignFields index={0} design={chart} onChange={onChange} />)
    const kind = screen.getByLabelText('admin.socialPosts.design.chartKind')
    expect(within(kind).getAllByRole('option')).toHaveLength(3)
    fireEvent.change(kind, { target: { value: 'SCALE' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, chart: { ...chart.chart, kind: 'SCALE' } })
    fireEvent.change(screen.getByLabelText('admin.socialPosts.design.chartFrom'), { target: { value: 'Ligero' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, chart: { ...chart.chart, from: 'Ligero' } })
    fireEvent.change(screen.getByLabelText('admin.socialPosts.design.chartTo'), { target: { value: 'Intenso' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, chart: { ...chart.chart, to: 'Intenso' } })
    expect(screen.getByLabelText('admin.socialPosts.design.chartTo')).toHaveAttribute('maxLength', '24')
    fireEvent.change(screen.getByLabelText('admin.socialPosts.design.rowLabel {"index":1}'), { target: { value: 'Taninos' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, chart: { ...chart.chart, rows: [{ label: 'Taninos', value: 4, versus: null }] } })
    fireEvent.change(screen.getByLabelText('admin.socialPosts.design.value'), { target: { value: '2' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, chart: { ...chart.chart, rows: [{ label: 'Cuerpo', value: 2, versus: null }] } })
    expect(screen.queryByText(/design.removeRow/)).not.toBeInTheDocument()
    expect(screen.queryByText('admin.socialPosts.design.removeChart')).not.toBeInTheDocument()
    fireEvent.click(screen.getByText('admin.socialPosts.design.addRow'))
    expect(onChange).toHaveBeenLastCalledWith({ ...chart, chart: { ...chart.chart, rows: [...chart.chart!.rows, { label: '', value: 3, versus: null }] } })
  })

  it('compares two spots and two values on a versus slide, without a scale, and adds or removes its chart', () => {
    const { rerender } = render(<SlideDesignFields index={2} design={versus} onChange={onChange} />)
    expect(screen.getByLabelText('admin.socialPosts.design.spotA')).toHaveValue('glass-white')
    const spotB = screen.getByLabelText('admin.socialPosts.design.spotB')
    expect(spotB).toHaveValue('glass-red')
    fireEvent.change(spotB, { target: { value: 'glass-rose' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...versus, versusSpot: 'glass-rose' })
    fireEvent.change(spotB, { target: { value: '' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...versus, versusSpot: null })
    expect(within(screen.getByLabelText('admin.socialPosts.design.chartKind')).getAllByRole('option')).toHaveLength(2)
    fireEvent.change(screen.getAllByLabelText('admin.socialPosts.design.valueB')[1]!, { target: { value: '1' } })
    expect(onChange).toHaveBeenLastCalledWith({ ...versus, chart: { ...versus.chart, rows: [versus.chart!.rows[0], { label: 'Acidez', value: 4, versus: 1 }] } })
    fireEvent.click(screen.getByText('admin.socialPosts.design.removeRow {"index":1}'))
    expect(onChange).toHaveBeenLastCalledWith({ ...versus, chart: { ...versus.chart, rows: [versus.chart!.rows[1]] } })
    fireEvent.click(screen.getByText('admin.socialPosts.design.removeChart'))
    expect(onChange).toHaveBeenLastCalledWith({ ...versus, chart: null })

    rerender(<SlideDesignFields index={2} design={{ ...versus, chart: null }} onChange={onChange} />)
    expect(screen.queryByLabelText('admin.socialPosts.design.chartKind')).not.toBeInTheDocument()
    fireEvent.click(screen.getByText('admin.socialPosts.design.addChart'))
    expect(onChange).toHaveBeenLastCalledWith({
      ...versus, chart: { kind: 'DOTS', from: null, to: null, rows: [{ label: '', value: 3, versus: 3 }] },
    })
  })

  it('stops adding rows at five', () => {
    const rows = Array.from({ length: 5 }, (_, index) => ({ label: `F${index}`, value: 2, versus: null }))
    render(<SlideDesignFields index={0} design={{ ...chart, chart: { ...chart.chart!, rows } }} onChange={onChange} />)
    expect(screen.queryByText('admin.socialPosts.design.addRow')).not.toBeInTheDocument()
  })
})
