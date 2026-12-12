import { useLocalizedQueryRefresh } from '@hooks/useLocalizedQueryRefresh'

/** Renders nothing; refetches backend-localized queries after a language switch. */
export function LocalizedQueryRefresh() {
  useLocalizedQueryRefresh()
  return null
}
