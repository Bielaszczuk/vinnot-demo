import { useEffect, useRef } from 'react'
import { captureFocusOrigin, focusableWithin, trapTabKey } from './focusTrap'

/**
 * Focus handling for an always-mounted dialog (for example the mobile drawer):
 * while active it moves focus inside, keeps Tab inside, closes on Escape, and
 * returns focus to the element that opened it once it closes.
 */
export function useDialogFocus<T extends HTMLElement>(active: boolean, onEscape: () => void) {
  const ref = useRef<T>(null)
  const escapeRef = useRef(onEscape)
  useEffect(() => { escapeRef.current = onEscape }, [onEscape])

  useEffect(() => {
    const container = ref.current
    if (!active || !container) return
    const restoreFocus = captureFocusOrigin()
    ;(focusableWithin(container)[0] ?? container).focus()

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault()
        escapeRef.current()
        return
      }
      if (event.key === 'Tab') trapTabKey(event, container!)
    }

    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('keydown', handleKeyDown)
      restoreFocus()
    }
  }, [active])

  return ref
}
