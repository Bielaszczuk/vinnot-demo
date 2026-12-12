const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'

/** Keyboard-reachable controls inside a container, in document order, skipping hidden ones. */
export function focusableWithin(container: HTMLElement): HTMLElement[] {
  return [...container.querySelectorAll<HTMLElement>(FOCUSABLE)]
    .filter(element => !element.closest('[hidden], [aria-hidden="true"]') && element.tabIndex >= 0)
}

/**
 * Keeps Tab and Shift+Tab cycling inside a dialog: past the last control focus
 * wraps to the first and the other way round; with nothing focusable the dialog
 * itself keeps the focus.
 */
export function trapTabKey(event: KeyboardEvent, container: HTMLElement): void {
  const items = focusableWithin(container)
  const first = items[0]
  const last = items.at(-1)
  if (!first || !last) {
    event.preventDefault()
    container.focus()
    return
  }
  const current = document.activeElement
  const outside = current === container || !container.contains(current)
  if (event.shiftKey && (current === first || outside)) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && (current === last || outside)) {
    event.preventDefault()
    first.focus()
  }
}

/** How long after a dialog closes its opener may still disappear (for example a row refreshed after the action). */
const RESTORE_SETTLE_MS = 3000

/**
 * Remembers the control that is opening a dialog and returns how to give focus back to it. When that control
 * is gone, now or a moment later (the action removed it, or a refetch replaced its row), focus moves to the
 * nearest control still on the page instead of falling back to the document body.
 */
export function captureFocusOrigin(): () => void {
  const opener = document.activeElement instanceof HTMLElement && document.activeElement !== document.body
    ? document.activeElement
    : null
  const ancestors: HTMLElement[] = []
  for (let node = opener?.parentElement; node && node !== document.body; node = node.parentElement) ancestors.push(node)
  const focusNearest = () => {
    // Only when focus was lost: never take it from wherever the page already moved it.
    if (document.activeElement !== document.body && document.activeElement !== null) return
    const anchor = ancestors.find(node => node.isConnected && !node.closest('[inert]') && focusableWithin(node).length > 0)
    if (anchor) focusableWithin(anchor)[0]!.focus()
  }
  return () => {
    if (!opener) return
    if (!opener.isConnected) {
      focusNearest()
      return
    }
    if (opener.closest('[inert]')) return
    opener.focus()
    const observer = new MutationObserver(() => {
      if (opener.isConnected) return
      stop()
      focusNearest()
    })
    const timer = window.setTimeout(() => stop(), RESTORE_SETTLE_MS)
    function stop() {
      observer.disconnect()
      window.clearTimeout(timer)
    }
    observer.observe(document.body, { childList: true, subtree: true })
  }
}
