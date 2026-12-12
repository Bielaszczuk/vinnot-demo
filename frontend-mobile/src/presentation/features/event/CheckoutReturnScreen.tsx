import { ScrollView, Text, StyleSheet } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useLocalSearchParams, useRouter, type Href } from "expo-router";
import { useTranslation } from "react-i18next";
import { checkoutReturnDetails } from "@/domain/event/checkoutReturn";
import { useCheckoutReceipt } from "@/presentation/hooks/useCheckoutReceipt";
import { AppHeader } from "@/presentation/components/layout";
import { Button } from "@/presentation/components/ui/Button";
import { EmptyState, type IllustrationKey } from "@/presentation/components/ui/Feedback";
import { neutral } from "@/shared/theme/tokens";
import { fontSizes } from "@/shared/theme/typography";

/** Each receipt state has its own art: waiting states share the timeout scene. */
const RECEIPT_ILLUSTRATIONS: Record<ReturnType<typeof useCheckoutReceipt>["status"], IllustrationKey> = {
  CONFIRMED: "paymentConfirmed",
  PENDING: "timeout",
  REVIEW: "timeout",
  NOT_COMPLETED: "paymentNotCompleted",
  REFUND_PENDING: "refund",
  REFUNDED: "refund",
  UNAVAILABLE: "server",
  INVALID: "notFound",
};

/** Public status only. Ticket navigation enters the existing authenticated shell. */
export function CheckoutReturnScreen() {
  const params = useLocalSearchParams<{ receipt?: string; ticketId?: string }>();
  const router = useRouter();
  const { t } = useTranslation();
  const details = checkoutReturnDetails(
    new URLSearchParams({
      receipt: typeof params.receipt === "string" ? params.receipt : "",
      ticketId: typeof params.ticketId === "string" ? params.ticketId : "",
    }),
  );
  const { status, refresh, refreshing } = useCheckoutReceipt(details?.receipt ?? null);
  return (
    <SafeAreaView style={styles.screen} edges={["left", "right", "bottom"]}>
      <AppHeader
        title={t("tickets.payment")}
        showBack
        onBack={() => router.replace("/my-tickets" as Href)}
      />
      <ScrollView contentContainerStyle={styles.content}>
        <EmptyState
          illustration={RECEIPT_ILLUSTRATIONS[status]}
          title={t(`tickets.receipt.${status}.title`)}
          style={styles.state}
        />
        <Text accessibilityLiveRegion="polite" style={styles.body}>
          {t(`tickets.receipt.${status}.body`)}
        </Text>
        <Button
          onPress={() =>
            router.replace(
              (details?.ticketId ? `/my-tickets/${details.ticketId}` : "/my-tickets") as Href,
            )
          }
        >
          {t(details?.ticketId ? "tickets.view" : "tickets.title")}
        </Button>
        {details?.ticketId && (
          <Button variant="outline" onPress={() => router.replace("/my-tickets" as Href)}>
            {t("tickets.title")}
          </Button>
        )}
        {(status === "PENDING" || status === "UNAVAILABLE") && details && (
          <Button variant="ghost" onPress={refresh} loading={refreshing} disabled={refreshing}>
            {t("tickets.refresh")}
          </Button>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}
const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: neutral[0] },
  content: { flexGrow: 1, padding: 28, gap: 22, alignItems: "center", justifyContent: "center" },
  state: { flex: 0, padding: 0, width: "100%" },
  body: {
    fontFamily: "Poppins_400Regular",
    fontSize: fontSizes.base,
    lineHeight: 25,
    color: neutral[600],
    textAlign: "center",
  },
});
