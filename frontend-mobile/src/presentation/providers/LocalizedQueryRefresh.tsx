import { useLocalizedQueryRefresh } from "@/presentation/hooks/useLocalizedQueryRefresh";

/** Renders nothing; refetches backend-localized queries when the app language changes. */
export function LocalizedQueryRefresh() {
  useLocalizedQueryRefresh();
  return null;
}
