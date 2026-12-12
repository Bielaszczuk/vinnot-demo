import { useTranslation } from 'react-i18next'
import { eventBookingErrorKey } from '@domain/event/eventBookingError'
import { normalizeError } from '@shared/utils/apiError'
import { isEventPaymentsEnabled } from '@/shared/config/featureFlags'
import { useEventCheckout } from '@/presentation/hooks/useEventCheckout'
import { useToast } from '@hooks/useToast'

/**
 * Starts (or retries) the online payment of a registration, with the same feedback wherever it is offered: the event
 * page and the ticket. `enabled` is false while event payments are switched off; the checkout itself stays in the
 * payment checkout use case.
 */
export function useRegistrationPayment() {
  const { t } = useTranslation()
  const { addToast } = useToast()
  const checkout = useEventCheckout()
  const pay = async (eventId: string, registrationId: string) => {
    try {
      if (!await checkout.start(eventId, registrationId)) addToast({ type: 'info', message: t('eventBooking.checkoutPending') })
    } catch (error) {
      addToast({ type: 'error', message: t(eventBookingErrorKey(normalizeError(error).code, 'eventBooking.checkoutError')) })
    }
  }
  return { enabled: isEventPaymentsEnabled(), pending: checkout.pending, pay }
}
