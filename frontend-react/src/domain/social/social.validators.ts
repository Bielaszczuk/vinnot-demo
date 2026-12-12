/** Longest bio a profile accepts, matching the backend limit (counted in Unicode code points). */
export const BIO_MAX_LENGTH = 160

/** The bio as it is stored: trimmed; an empty bio clears it. */
export function normalizeBio(value: string): string {
  return value.trim()
}

/** Characters as the server counts them: code points, so an emoji is one character, not two UTF-16 units. */
export function bioLength(value: string): number {
  return Array.from(value).length
}

export function isBioTooLong(value: string): boolean {
  return bioLength(normalizeBio(value)) > BIO_MAX_LENGTH
}

/** Characters left for the counter; negative when the text is over the limit. */
export function bioRemaining(value: string): number {
  return BIO_MAX_LENGTH - bioLength(value)
}

/** Typed or pasted text cut at the limit without splitting a character. */
export function clampBio(value: string): string {
  return bioLength(value) > BIO_MAX_LENGTH ? Array.from(value).slice(0, BIO_MAX_LENGTH).join('') : value
}
