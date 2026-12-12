import { useEffect, useRef } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { languageDependentQueryKeys } from '@hooks/queries/queryKeys'

/**
 * Refetches the queries whose responses carry text the backend localizes from Accept-Language (such as
 * wine submission reason labels) after a language switch, so the cache does not keep the old language.
 * The rest of the cache is language independent and stays.
 */
export function useLocalizedQueryRefresh(): void {
  const queryClient = useQueryClient()
  const { i18n } = useTranslation()
  const language = i18n.language
  const previousLanguage = useRef(language)

  useEffect(() => {
    if (previousLanguage.current === language) return
    previousLanguage.current = language
    for (const queryKey of languageDependentQueryKeys) void queryClient.invalidateQueries({ queryKey })
  }, [language, queryClient])
}
