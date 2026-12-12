import { useTranslation } from "react-i18next";
import { EmptyState } from "@/presentation/components/ui/Feedback";
import { illustrationForState, resolveIllustratedState } from "@/presentation/feedback/illustratedState";

/** A failed admin read: the illustration names the kind of failure; without the error it shows the server one. */
export function AdminQueryError({
  error,
  retry,
  compact = false,
}: {
  error?: unknown;
  retry: () => unknown;
  /** For sheets and sections that share the screen with other content. */
  compact?: boolean;
}) {
  const { t } = useTranslation();
  return (
    <EmptyState
      compact={compact}
      illustration={illustrationForState(resolveIllustratedState(error))}
      title={t("admin.feedback.loadError")}
      description={t("admin.feedback.retryDescription")}
      action={{
        label: t("common.retry"),
        onPress: () => {
          void retry();
        },
      }}
    />
  );
}
