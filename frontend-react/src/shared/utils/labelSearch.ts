/** Lower case without accents, so "rio" finds "Río" and "RIOJA". */
function folded(text: string): string {
  return text.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim()
}

/** Options whose label contains the typed text, ignoring accents and case; at most `limit`, in the given order. */
export function filterByLabel<T extends { label: string }>(options: readonly T[], query: string, limit: number): T[] {
  const text = folded(query)
  if (!text) return []
  const found: T[] = []
  for (const option of options) {
    if (found.length >= limit) break
    if (folded(option.label).includes(text)) found.push(option)
  }
  return found
}
