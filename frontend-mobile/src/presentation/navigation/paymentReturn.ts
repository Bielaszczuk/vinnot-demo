import { checkoutReturnDetails } from "@/domain/event/checkoutReturn";
import { paymentReturnNavigation } from "@/application/services/paymentReturnNavigation";

export function paymentReturnDestination(path: string): string | null {
  if (path.startsWith("vinnot://payments/return") || path.startsWith("/payments/return")) {
    if (path.length > 2048) return "/my-tickets";
    try {
      const url = new URL(path, "https://vinnot.com");
      const native =
        url.protocol === "vinnot:" && url.hostname === "payments" && url.pathname === "/return";
      const relative = path.startsWith("/payments/return?") && url.pathname === "/payments/return";
      if ((!native && !relative) || url.username || url.password || url.port || url.hash)
        return "/my-tickets";
      const details = checkoutReturnDetails(url.searchParams);
      if (!details) return "/my-tickets";
      const params = new URLSearchParams({ receipt: details.receipt });
      if (details.ticketId) params.set("ticketId", details.ticketId);
      return `/payments/return?${params}`;
    } catch {
      return "/my-tickets";
    }
  }
  const connected = CONNECTED_RETURN.exec(path);
  if (!connected) return null;
  // The web callback reopens the app with result=error when linking failed (QM3-14).
  if (connected[1] === "error") paymentReturnNavigation.linkFailed();
  return paymentReturnNavigation.destination();
}

/** The Mercado Pago account-link return, optionally with its outcome and nothing else. */
const CONNECTED_RETURN = /^(?:vinnot:\/\/payments|\/payments)\/connected(?:\?result=(error|success))?$/;
