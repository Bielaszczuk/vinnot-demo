import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router-dom'
import { useAuth } from '@hooks/useAuth'
import { useFollowUser } from '@hooks/queries/social/useFollowUser'
import { useFollowList, useUserProfile, type FollowListKind } from '@hooks/queries/social/useSocialQueries'
import type { SocialUser } from '@domain/social/social.types'
import { isMissingByIdError } from '@/presentation/feedback/illustratedState'

/** View model of /users/:id/followers and /users/:id/following. */
export function useFollowListViewModel(kind: FollowListKind) {
  const { t } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const { user } = useAuth()
  const [page, setPage] = useState(0)
  const profileQuery = useUserProfile(id)
  const profile = profileQuery.data
  const list = useFollowList(id, kind, page)
  const follow = useFollowUser()
  const name = profile?.displayName
  // A missing person (or a malformed id) cannot get better with a retry; anything else can.
  const isMissing = !id || [profileQuery, list].some((query) => query.isError && isMissingByIdError(query.error))

  return {
    t,
    userId: id ?? '',
    // Without the person's name the title is the plain list name, never "Followers of ".
    title: name
      ? t(kind === 'followers' ? 'social.followersOf' : 'social.followingOf', { name })
      : t(kind === 'followers' ? 'social.counters.followers' : 'social.counters.following'),
    emptyText: kind === 'followers' ? t('social.followersEmpty') : t('social.followingEmpty'),
    viewerId: user?.id,
    list: list.data,
    isLoading: list.isPending,
    isMissing,
    isError: list.isError && !isMissing,
    error: list.error,
    retry: () => void list.refetch(),
    page,
    setPage,
    isPending: follow.isPending,
    toggleFollow: (row: SocialUser) => follow.toggle({ id: row.id, following: row.following }),
  }
}
