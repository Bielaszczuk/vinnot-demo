import { useCallback, useState } from 'react'
import { useDebouncedCallback } from '@hooks/useDebouncedCallback'

/**
 * A search box whose text lives in the URL (see `useUrlFilters`). The box keeps what is typed and
 * `write` puts it into the URL after a pause.
 *
 * Binding the box straight to the URL loses characters when typing fast: the router applies URL
 * changes in a transition, so they render after the next keystrokes. For the same reason the URL
 * still shows the old text for a moment after each write; only a URL change that is not the last
 * write (Back, a shared link, "clear filters") replaces the text in the box.
 */
export function useUrlSearchInput(urlSearch: string, write: (value: string) => void, delay = 350) {
  const [search, setSearch] = useState(urlSearch)
  const [seenUrlSearch, setSeenUrlSearch] = useState(urlSearch)
  const [writtenSearch, setWrittenSearch] = useState<string | null>(null)
  if (urlSearch !== seenUrlSearch) {
    setSeenUrlSearch(urlSearch)
    setWrittenSearch(null)
    if (urlSearch !== writtenSearch) setSearch(urlSearch)
  }
  const writeLater = useDebouncedCallback((value: string) => {
    setWrittenSearch(value)
    write(value)
  }, delay)
  const changeSearch = useCallback((value: string) => {
    setSearch(value)
    writeLater(value)
  }, [writeLater])

  return { search, changeSearch }
}
