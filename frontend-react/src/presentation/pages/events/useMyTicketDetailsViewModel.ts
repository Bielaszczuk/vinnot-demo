import { useMyTicket } from "@/presentation/hooks/queries/event/useMyTickets";
import { useRegistrationPayment } from "@/presentation/hooks/useRegistrationPayment";
import { isTicketAbsent } from "@/domain/event/eventTicket";
import { canStartOnlinePayment } from "@/domain/event/eventRegistrationActions";
import { normalizeError } from "@/shared/utils/apiError";

/** Ticket detail state: a truly absent ticket is "not found"; any other failure can be retried. */
export function useMyTicketDetailsViewModel(id: string | undefined) {
  const query = useMyTicket(id);
  const payment = useRegistrationPayment();
  const absent = query.isError && isTicketAbsent(normalizeError(query.error));
  const ticket = query.isError ? undefined : query.data;
  // The same payment the event page offers: a ticket still awaiting payment (a declined attempt included) can pay
  // again, unless the event was cancelled or payments are switched off.
  const canPay = !!ticket && payment.enabled && ticket.eventStatus !== "CANCELLED" && canStartOnlinePayment(ticket);
  return {
    ticket,
    isLoading: Boolean(query.isLoading),
    notFound: !id || absent || (!query.isLoading && !query.isError && !query.data),
    loadFailed: Boolean(query.isError) && !absent,
    loadError: query.error,
    retry: () => void query.refetch(),
    pay: canPay ? () => void payment.pay(ticket.eventId, ticket.id) : undefined,
    payPending: payment.pending,
  };
}
