import { AppHeader } from "@/presentation/components/layout";

/** Public deep links also need a destination when there is no navigation history. */
export function PublicHeader({ title, showBack = true }: { title: string; showBack?: boolean }) {
  return <AppHeader title={title} showBack={showBack} backFallback="/" />;
}
