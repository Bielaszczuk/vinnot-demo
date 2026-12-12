import { describe, expect, it } from 'vitest'
import { catalogTotal } from './wine.catalogTotal'

describe('catalog total', () => {
  it('is exact only when the server says so', () => {
    expect(catalogTotal(41, true)).toEqual({ value: 41, exact: true })
    expect(catalogTotal(21, false)).toEqual({ value: 21, exact: false })
  })

  it('treats a total at the public result window as a floor when the server sends no flag', () => {
    expect(catalogTotal(500, undefined)).toEqual({ value: 500, exact: false })
    expect(catalogTotal(499, undefined)).toEqual({ value: 499, exact: true })
  })
})
