import { StyleSheet } from "react-native";
import { useTranslation } from "react-i18next";
import type { ApiError } from "@/application/operations";
import { EmptyState } from "@/presentation/components/ui/Feedback";
import { illustrationForState, resolveIllustratedState } from "@/presentation/feedback/illustratedState";

interface WineComparisonErrorStateProps {
  error?: ApiError;
  onRetry: () => void;
}

/** A failed comparison: the illustration names the kind of failure, the copy explains it. */
export function WineComparisonErrorState({
  error,
  onRetry,
}: WineComparisonErrorStateProps) {
  const { t } = useTranslation();
  const timedOut = error?.code === "TIMEOUT";
  const offline = error?.code === "NETWORK_ERROR";

  return (
    <EmptyState
      compact
      illustration={illustrationForState(resolveIllustratedState(error))}
      title={timedOut ? t("compare.error.timeoutTitle") : t("compare.error.networkTitle")}
      description={
        timedOut
          ? t("compare.error.timeoutDescription")
          : offline
            ? t("compare.error.networkDescription")
            : t("compare.error.serviceDescription")
      }
      action={{ label: t("compare.error.retry"), onPress: onRetry }}
      style={styles.state}
    />
  );
}

const styles = StyleSheet.create({
  state: { flex: 0, paddingHorizontal: 0 },
});
