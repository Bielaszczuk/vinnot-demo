import { useTranslation } from 'react-i18next';
import { eventBookingErrorKey } from '@/domain/event/eventBookingError';
import { useEventCheckout } from '@/presentation/hooks/useEventCheckout';
import { useToast } from '@/presentation/providers/ToastProvider';
import { getMutationErrorCode } from '@/presentation/store/mutationAdapter';
import { env } from '@/shared/config/env';

/**
 * Starts (or retries) the online payment of a registration, with the same feedback wherever it is offered: the event
 * detail and the ticket. `enabled` is false while event payments are switched off; the checkout itself stays in the
 * payment checkout use case.
 */
export function useRegistrationPayment() {
  const { t } = useTranslation();
  const { showError } = useToast();
  const checkout = useEventCheckout();
  const pay = async (eventId: string, registrationId: string) => {
    try {
      if (!await checkout.start(eventId, registrationId)) showError(t('eventBooking.checkoutPending'));
    } catch (error) {
      showError(t(eventBookingErrorKey(getMutationErrorCode(error), 'eventBooking.checkoutError')));
    }
  };
  return { enabled: env.eventPaymentsEnabled, pending: checkout.pending, pay };
}
