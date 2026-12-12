import { afterEach, expect, it, vi } from 'vitest'
import { captureFocusOrigin, focusableWithin, trapTabKey } from './focusTrap'

afterEach(() => { document.body.innerHTML = '' })

function dialog(html: string) {
  const container = document.createElement('div')
  container.tabIndex = -1
  container.innerHTML = html
  document.body.append(container)
  return container
}

const tab = (shiftKey = false) => new KeyboardEvent('keydown', { key: 'Tab', shiftKey, cancelable: true })

it('lists only the controls a keyboard can reach', () => {
  const container = dialog('<button>a</button><button disabled>b</button><div hidden><button>c</button></div><a href="#">d</a><span tabindex="-1">e</span>')
  expect(focusableWithin(container).map(element => element.textContent)).toEqual(['a', 'd'])
})

it('wraps Tab from the last control to the first and Shift+Tab from the first to the last', () => {
  const container = dialog('<button>first</button><button>last</button>')
  const [first, last] = focusableWithin(container)
  last!.focus()
  const forward = tab()
  trapTabKey(forward, container)
  expect(document.activeElement).toBe(first)
  expect(forward.defaultPrevented).toBe(true)
  const backward = tab(true)
  trapTabKey(backward, container)
  expect(document.activeElement).toBe(last)
})

it('lets Tab move normally between inner controls', () => {
  const container = dialog('<button>first</button><button>middle</button><button>last</button>')
  focusableWithin(container)[0]!.focus()
  const event = tab()
  trapTabKey(event, container)
  expect(event.defaultPrevented).toBe(false)
})

it('brings focus back in from outside and holds it on an empty dialog', () => {
  const outside = document.createElement('button')
  document.body.append(outside)
  const container = dialog('<button>only</button>')
  outside.focus()
  trapTabKey(tab(), container)
  expect(document.activeElement).toBe(focusableWithin(container)[0])
  const empty = dialog('<p>text</p>')
  const event = tab()
  trapTabKey(event, empty)
  expect(event.defaultPrevented).toBe(true)
  expect(document.activeElement).toBe(empty)
})

function openFrom(element: HTMLElement) {
  element.focus()
  return captureFocusOrigin()
}

it('returns focus to the opener when it is still there', () => {
  const page = dialog('<div><button>other</button><button>opener</button></div>')
  const opener = page.querySelectorAll('button')[1]!
  const restore = openFrom(opener)
  page.querySelector('button')!.blur()
  restore()
  expect(document.activeElement).toBe(opener)
})

it('moves focus to the nearest remaining control when the action removed the opener', () => {
  const page = dialog('<ul><li><span>Ana</span><button>Approve</button><button>Reject</button></li></ul>')
  const [approve, reject] = page.querySelectorAll('button')
  const restore = openFrom(reject!)
  reject!.remove()
  restore()
  expect(document.activeElement).toBe(approve)
})

it('also recovers when a refresh removes the opener right after the dialog closed', async () => {
  const page = dialog('<section><button>Cancel event</button><a href="#">Edit</a></section>')
  const opener = page.querySelector('button')!
  const restore = openFrom(opener)
  opener.blur()
  restore()
  expect(document.activeElement).toBe(opener)
  opener.remove()
  await vi.waitFor(() => expect(document.activeElement).toBe(page.querySelector('a')))
})

it('leaves focus alone when the page already moved it, nothing remains around the opener or nothing was focused', async () => {
  const page = dialog('<div><button>opener</button><input aria-label="search"></div>')
  const opener = page.querySelector('button')!
  const search = page.querySelector('input')!
  const restore = openFrom(opener)
  restore()
  search.focus()
  opener.remove()
  await Promise.resolve()
  expect(document.activeElement).toBe(search)
  const alone = dialog('<button>alone</button>').querySelector('button')!
  const restoreAlone = openFrom(alone)
  document.body.innerHTML = ''
  restoreAlone()
  expect(document.activeElement).toBe(document.body)
  captureFocusOrigin()()
  expect(document.activeElement).toBe(document.body)
})

it('does not focus an opener that is behind another dialog', () => {
  const page = dialog('<div><button>behind</button></div>')
  const restore = openFrom(page.querySelector('button')!)
  page.querySelector('button')!.blur()
  page.firstElementChild!.setAttribute('inert', '')
  restore()
  expect(document.activeElement).toBe(document.body)
})
