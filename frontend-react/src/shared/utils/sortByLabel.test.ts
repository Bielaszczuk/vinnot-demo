import { describe, expect, it } from 'vitest'
import { sortByLabel, sortTexts } from './sortByLabel'

describe('sortByLabel', () => {
  it('orders Spanish labels with accents where a reader expects them', () => {
    const options = [{ value: 'BT', label: 'Bután' }, { value: 'BE', label: 'Bélgica' }, { value: 'AL', label: 'Albania' }]
    expect(sortByLabel(options, 'es-AR').map((option) => option.label)).toEqual(['Albania', 'Bélgica', 'Bután'])
  })

  it('orders by the translated label, not the stored value, and leaves the input untouched', () => {
    const options = [{ value: 'Alemania', label: 'Germany' }, { value: 'Albania', label: 'Albania' }, { value: 'Francia', label: 'France' }]
    expect(sortByLabel(options, 'en-US').map((option) => option.value)).toEqual(['Albania', 'Francia', 'Alemania'])
    expect(options[0]!.value).toBe('Alemania')
  })
})

describe('sortTexts', () => {
  it('ignores case and accents and compares numbers by value', () => {
    expect(sortTexts(['valle 10', 'Ávila', 'Valle 9', 'mendoza'], 'es-AR')).toEqual(['Ávila', 'mendoza', 'Valle 9', 'valle 10'])
  })
})
