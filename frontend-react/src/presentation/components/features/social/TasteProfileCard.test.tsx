import { fireEvent, render, screen } from '@testing-library/react'
import { expect, it, vi } from 'vitest'
import { TasteProfileCard, type TasteStructureEditor } from './TasteProfileCard'

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))
vi.mock('./TasteWheel', () => ({ TasteWheel: () => null }))

const editor = (editing: boolean): TasteStructureEditor => ({
  editing,
  values: { ACIDITY: 50, BODY: 50, TANNIN: 50, SWEETNESS: 50 },
  start: vi.fn(), cancel: vi.fn(), change: vi.fn(), save: vi.fn(), reset: vi.fn(),
  busy: false, saving: false, resetting: false, canReset: false, failed: false,
})

it('keeps the keyboard on «Adjust» after leaving the sliders with Cancel', () => {
  const card = (value: TasteStructureEditor) => <TasteProfileCard wheel={null} traits={null} isOwn editor={value} />
  const view = render(card(editor(true)))
  const cancel = screen.getByRole('button', { name: 'social.tasteProfile.adjust.cancel' })
  cancel.focus()
  fireEvent.click(cancel)
  view.rerender(card(editor(false)))
  expect(screen.getByRole('button', { name: 'social.tasteProfile.adjust.start' })).toHaveFocus()
})

it('does not steal focus the member already moved elsewhere', () => {
  const outside = document.createElement('input')
  document.body.append(outside)
  const card = (value: TasteStructureEditor) => <TasteProfileCard wheel={null} traits={null} isOwn editor={value} />
  const view = render(card(editor(true)))
  outside.focus()
  view.rerender(card(editor(false)))
  expect(outside).toHaveFocus()
  outside.remove()
})
