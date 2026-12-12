import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { useFocusReturnAfterBusy } from './useFocusReturnAfterBusy'

function Trigger({ busy }: { busy: boolean }) {
  const ref = useFocusReturnAfterBusy<HTMLButtonElement>(busy)
  return (
    <>
      <button ref={ref} type="button" disabled={busy}>Delete account</button>
      <button type="button">Elsewhere</button>
    </>
  )
}

afterEach(cleanup)

describe('useFocusReturnAfterBusy', () => {
  it('gives focus back to the trigger when the action ends and focus was left on the page body', () => {
    const { rerender } = render(<Trigger busy={false} />)
    const trigger = screen.getByRole('button', { name: 'Delete account' })
    trigger.focus()
    // A disabled control loses focus, and a dialog closed meanwhile has nothing to give it back to.
    trigger.blur()
    rerender(<Trigger busy />)
    expect(document.activeElement).toBe(document.body)
    rerender(<Trigger busy={false} />)
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Delete account' }))
  })

  it('never takes focus from where the person already moved it', () => {
    const { rerender } = render(<Trigger busy />)
    screen.getByRole('button', { name: 'Elsewhere' }).focus()
    rerender(<Trigger busy={false} />)
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Elsewhere' }))
  })

  it('does nothing while the action has not run', () => {
    const { rerender } = render(<Trigger busy={false} />)
    rerender(<Trigger busy={false} />)
    expect(document.activeElement).toBe(document.body)
  })
})
