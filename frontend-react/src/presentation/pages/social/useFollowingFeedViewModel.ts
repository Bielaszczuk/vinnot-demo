import { useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import { useFollowingFeed } from '@hooks/queries/social/useSocialQueries'
import { useUrlFilters } from '@hooks/useUrlFilters'

const NO_FILTERS = [] as const

export const FEED_PAGE_SIZE = 10

/** View model of /feed: every approved review from followed people, paginated; the page lives in the URL. */
export function useFollowingFeedViewModel() {
  const { t, i18n } = useTranslation()
  const { page, update } = useUrlFilters(NO_FILTERS)
  const setPage = useCallback((next: number) => update({ page: next }), [update])
  const feed = useFollowingFeed(page, FEED_PAGE_SIZE)
  const formatDate = useCallback(
    (date: Date) => new Intl.DateTimeFormat(i18n.language, { day: 'numeric', month: 'short', year: 'numeric' }).format(date),
    [i18n.language],
  )

  return {
    t,
    feed: feed.data,
    isLoading: feed.isPending,
    isError: feed.isError,
    error: feed.error,
    retry: () => void feed.refetch(),
    page,
    setPage,
    formatDate,
  }
}
