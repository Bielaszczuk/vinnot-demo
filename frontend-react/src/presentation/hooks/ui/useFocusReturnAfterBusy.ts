import { useEffect, useRef } from 'react'

/**
 * Gives focus back to the control that started a busy action once the action ends. While it runs the control is
 * disabled, so the browser drops its focus, and a dialog opened meanwhile (the identity confirmation) has no opener
 * to return to when it is cancelled. Focus only moves when it was lost to the page body, never away from where the
 * person put it.
 */
export function useFocusReturnAfterBusy<T extends HTMLElement>(busy: boolean) {
  const trigger = useRef<T>(null)
  const wasBusy = useRef(busy)
  useEffect(() => {
    const ended = wasBusy.current && !busy
    wasBusy.current = busy
    if (!ended) return
    const lost = document.activeElement === null || document.activeElement === document.body
    if (lost && trigger.current?.isConnected) trigger.current.focus()
  }, [busy])
  return trigger
}
