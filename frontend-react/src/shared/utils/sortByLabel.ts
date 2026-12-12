/**
 * Orders displayed lists the way people read them in the interface language: accents and case do not move an entry
 * (Spanish "Bélgica" comes before "Bután", unlike a binary sort) and numbers compare by value.
 */
function collatorFor(locale: string | undefined): Intl.Collator {
  return new Intl.Collator(locale, { sensitivity: 'base', numeric: true })
}

/** Texts sorted for the interface language; the input is not changed. */
export function sortTexts(texts: readonly string[], locale: string | undefined): string[] {
  const collator = collatorFor(locale)
  return [...texts].sort(collator.compare)
}

/** Options sorted by their translated label, never by their stored value; the input is not changed. */
export function sortByLabel<T extends { label: string }>(options: readonly T[], locale: string | undefined): T[] {
  const collator = collatorFor(locale)
  return [...options].sort((left, right) => collator.compare(left.label, right.label))
}
