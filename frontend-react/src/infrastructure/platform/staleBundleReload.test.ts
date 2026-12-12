import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { installStaleBundleReload } from './staleBundleReload'

const KEY = 'vinnot.staleBundleReload.v1'

function fakeWindow(storage: Pick<Storage, 'getItem' | 'setItem'>) {
  const listeners: Array<(event: Event) => void> = []
  const reload = vi.fn()
  const target = {
    addEventListener: (type: string, listener: (event: Event) => void) => { if (type === 'vite:preloadError') listeners.push(listener) },
    location: { reload },
    sessionStorage: storage,
  }
  const failChunk = () => {
    const event = new Event('vite:preloadError', { cancelable: true })
    for (const listener of listeners) listener(event)
    return event
  }
  return { target: target as unknown as Window, reload, failChunk }
}

function memoryStorage() {
  const values = new Map<string, string>()
  return { getItem: (key: string) => values.get(key) ?? null, setItem: (key: string, value: string) => { values.set(key, value) } }
}

describe('reload after a deploy removed the chunks of an open tab', () => {
  beforeEach(() => { vi.useFakeTimers(); vi.setSystemTime(new Date('2026-11-13T10:00:00Z')) })
  afterEach(() => { vi.useRealTimers() })

  it('reloads once to pick up the new build instead of failing the language switch', () => {
    const storage = memoryStorage()
    const { target, reload, failChunk } = fakeWindow(storage)
    installStaleBundleReload(target)

    const event = failChunk()

    expect(reload).toHaveBeenCalledTimes(1)
    expect(event.defaultPrevented).toBe(true)
    expect(storage.getItem(KEY)).toBe(String(Date.now()))
  })

  it('does not loop when the chunk still fails right after that reload', () => {
    const storage = memoryStorage()
    storage.setItem(KEY, String(Date.now() - 5_000))
    const { target, reload, failChunk } = fakeWindow(storage)
    installStaleBundleReload(target)

    const event = failChunk()

    expect(reload).not.toHaveBeenCalled()
    expect(event.defaultPrevented).toBe(false)
  })

  it('reloads again for a later deploy in the same session', () => {
    const storage = memoryStorage()
    storage.setItem(KEY, String(Date.now() - 10 * 60_000))
    const { target, reload, failChunk } = fakeWindow(storage)
    installStaleBundleReload(target)

    failChunk()

    expect(reload).toHaveBeenCalledTimes(1)
  })

  it('leaves the error alone when session storage is blocked, since a loop could not be prevented', () => {
    const blocked = { getItem: () => { throw new Error('blocked') }, setItem: () => { throw new Error('blocked') } }
    const { target, reload, failChunk } = fakeWindow(blocked)
    installStaleBundleReload(target)

    const event = failChunk()

    expect(reload).not.toHaveBeenCalled()
    expect(event.defaultPrevented).toBe(false)
  })

  it('leaves the error alone when the reload mark cannot be saved', () => {
    const readOnly = { getItem: () => null, setItem: () => { throw new Error('quota') } }
    const { target, reload, failChunk } = fakeWindow(readOnly)
    installStaleBundleReload(target)

    failChunk()

    expect(reload).not.toHaveBeenCalled()
  })
})
