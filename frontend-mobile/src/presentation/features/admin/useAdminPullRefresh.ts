/**
 * Pull to refresh for admin lists: the spinner follows the person's pull only (background
 * refetches stay quiet) and ends when every refetch settles, failed ones included.
 */
import { useCallback, useRef, useState } from "react";

type Refetch = () => unknown;

export function useAdminPullRefresh(...refetches: Refetch[]) {
  const [refreshing, setRefreshing] = useState(false);
  const latest = useRef(refetches);
  latest.current = refetches;
  const onRefresh = useCallback(() => {
    setRefreshing(true);
    void Promise.allSettled(latest.current.map((refetch) => Promise.resolve().then(refetch))).finally(() =>
      setRefreshing(false),
    );
  }, []);
  return { refreshing, onRefresh };
}
