import { describe, expect, it } from 'vitest'
import { BIO_MAX_LENGTH, bioLength, bioRemaining, clampBio, isBioTooLong, normalizeBio } from './social.validators'

describe('bio rules', () => {
  it('allows at most 160 characters after trimming', () => {
    expect(BIO_MAX_LENGTH).toBe(160)
    expect(isBioTooLong('a'.repeat(160))).toBe(false)
    expect(isBioTooLong(`  ${'a'.repeat(160)}  `)).toBe(false)
    expect(isBioTooLong('a'.repeat(161))).toBe(true)
  })

  it('trims the bio before sending it', () => {
    expect(normalizeBio('  Malbec lover  ')).toBe('Malbec lover')
    expect(normalizeBio('   ')).toBe('')
  })

  it('counts the characters left', () => {
    expect(bioRemaining('')).toBe(160)
    expect(bioRemaining('abc')).toBe(157)
    expect(bioRemaining('a'.repeat(170))).toBe(-10)
  })

  it('counts characters as the server does, so an emoji is one character, not two', () => {
    const emoji = '\u{1F377}'
    expect(bioLength(emoji.repeat(100))).toBe(100)
    expect(isBioTooLong(emoji.repeat(160))).toBe(false)
    expect(isBioTooLong(emoji.repeat(161))).toBe(true)
    expect(bioRemaining(emoji.repeat(100))).toBe(60)
  })

  it('cuts typed or pasted text at 160 characters without splitting an emoji', () => {
    const emoji = '\u{1F377}'
    expect(clampBio(emoji.repeat(170))).toBe(emoji.repeat(160))
    expect(clampBio('Malbec')).toBe('Malbec')
  })
})
