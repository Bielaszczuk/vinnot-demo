import { describe, expect, it } from 'vitest'
import { filterByLabel } from './labelSearch'

const options = [{ label: 'Río Negro, Argentina' }, { label: 'Rioja, España' }, { label: 'Valle de Uco, Argentina' }]

describe('filterByLabel', () => {
  it('finds labels containing the typed text, ignoring accents, case and outer spaces', () => {
    expect(filterByLabel(options, '  RIO ', 10)).toEqual([options[0], options[1]])
    expect(filterByLabel(options, 'españa', 10)).toEqual([options[1]])
  })

  it('returns nothing for empty text and stops at the limit', () => {
    expect(filterByLabel(options, '   ', 10)).toEqual([])
    expect(filterByLabel(options, 'a', 2)).toEqual([options[0], options[1]])
  })
})
