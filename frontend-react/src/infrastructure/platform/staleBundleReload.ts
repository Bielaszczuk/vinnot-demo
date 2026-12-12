const key = 'vinnot.staleBundleReload.v1'
/** A chunk that still fails this soon after the reload is not a stale tab: the error is left to show. */
const loopWindowMs = 60_000

/**
 * A tab left open across a deploy still asks for the chunk files of the previous build (a locale file,
 * a lazy page), which no longer exist, so switching language or opening a page fails. On Vite's
 * `vite:preloadError` the page reloads once to pick up the new build. A mark in session storage stops
 * a reload loop; when that storage is blocked the error is left alone, since a loop could not be stopped.
 */
export function installStaleBundleReload(target: Window = window): void {
  target.addEventListener('vite:preloadError', (event) => {
    if (!markReload(target)) return
    event.preventDefault()
    target.location.reload()
  })
}

/** Saves the reload mark and tells whether reloading is safe now. */
function markReload(target: Window): boolean {
  try {
    const last = Number(target.sessionStorage.getItem(key))
    const now = Date.now()
    if (last && now - last < loopWindowMs) return false
    target.sessionStorage.setItem(key, String(now))
    return true
  } catch {
    return false
  }
}
