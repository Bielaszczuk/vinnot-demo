import { afterEach, expect, it, vi } from 'vitest'
import { browserNavigation } from './browserNavigation'

afterEach(() => vi.unstubAllGlobals())

it('leaves the app for an external page in the same tab', () => {
  const assign = vi.fn()
  vi.stubGlobal('window', { location: { assign } })

  browserNavigation.leaveTo('https://www.tiktok.com/v2/auth/authorize/?state=s')

  expect(assign).toHaveBeenCalledWith('https://www.tiktok.com/v2/auth/authorize/?state=s')
})

it('opens an external page in a new tab that cannot reach back into the app', () => {
  const open = vi.fn()
  vi.stubGlobal('window', { open })

  browserNavigation.openInNewTab('https://maps.google.com/?q=-33,-68')

  expect(open).toHaveBeenCalledWith('https://maps.google.com/?q=-33,-68', '_blank', 'noopener,noreferrer')
})
