import { useCallback, useEffect, useRef, useState } from 'react'
import { useClickOutside } from '@hooks/useClickOutside'

/**
 * Open state of a header dropdown: a click outside closes it, and Escape closes it and returns focus to the
 * button that opened it.
 */
export function useDropdownMenu<T extends HTMLElement = HTMLDivElement>() {
  const [open, setOpen] = useState(false)
  const triggerRef = useRef<HTMLButtonElement | null>(null)
  const close = useCallback(() => setOpen(false), [])
  const toggle = useCallback(() => setOpen((current) => !current), [])
  const containerRef = useClickOutside<T>(close)

  useEffect(() => {
    if (!open) return
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key !== 'Escape') return
      setOpen(false)
      triggerRef.current?.focus()
    }
    document.addEventListener('keydown', onKeyDown)
    return () => document.removeEventListener('keydown', onKeyDown)
  }, [open])

  return { open, close, toggle, containerRef, triggerRef }
}
