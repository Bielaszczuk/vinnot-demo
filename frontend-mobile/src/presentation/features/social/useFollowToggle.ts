/**
 * Follow / unfollow with an optimistic state: the button flips at once, the server call
 * runs behind it and a failure puts the previous state back with a message. The mutation
 * refreshes profiles, lists, the feed and suggestions when it succeeds.
 */
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useFollowMutations } from "@/presentation/hooks/queries/social";
import { useToast } from "@/presentation/providers/ToastProvider";
import { getMutationErrorStatus } from "@/presentation/store/mutationAdapter";

export function useFollowToggle(userId: string, serverFollowing: boolean) {
  const { t } = useTranslation();
  const { showError } = useToast();
  const { follow, unfollow } = useFollowMutations();
  const [override, setOverride] = useState<boolean | null>(null);
  const [lastServer, setLastServer] = useState(serverFollowing);

  // Once the refreshed server state arrives it is the truth again.
  if (lastServer !== serverFollowing) {
    setLastServer(serverFollowing);
    setOverride(null);
  }

  const following = override ?? serverFollowing;
  const pending = follow.isPending || unfollow.isPending;

  const toggle = () => {
    if (pending) return;
    const next = !following;
    setOverride(next);
    (next ? follow : unfollow).mutate(userId, {
      onError: (error) => {
        setOverride(null);
        // 404: the member left or blocked you; retrying would never work.
        showError(t(getMutationErrorStatus(error) === 404 ? "social.followUnavailable" : "social.followError"));
      },
    });
  };

  return { following, pending, toggle };
}
