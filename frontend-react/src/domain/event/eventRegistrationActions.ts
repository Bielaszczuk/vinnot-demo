import type { EventPaymentAttemptStatus, EventRegistration, EventRegistrationAction } from './event.types';

/** Payment confirmation belongs exclusively to the verified provider webhook. */
export function allowedRegistrationActions(registration: EventRegistration): EventRegistrationAction[] {
  if (registration.status === 'WAITLISTED') return ['APPROVE', 'REJECT'];
  if (registration.status === 'REQUESTED') {
    return Number(registration.totalAmount) > 0 ? ['REJECT'] : ['APPROVE', 'WAITLIST', 'REJECT'];
  }
  return ['AWAITING_PAYMENT', 'AWAITING_ATTENDEE_CONFIRMATION'].includes(registration.status) ? ['REJECT'] : [];
}

export function canRegisterAgain(registration: EventRegistration): boolean {
  return ['CANCELLED', 'EXPIRED', 'REJECTED'].includes(registration.status);
}

/**
 * A paid registration (or the ticket that shows it) still waiting for its online payment; a declined attempt leaves it
 * here, so the person can pay again.
 */
export function canStartOnlinePayment(
  registration: Pick<EventRegistration, 'totalAmount'> & { status: string; paymentStatus: string },
): boolean {
  return Number(registration.totalAmount) > 0
    && ['REQUESTED', 'AWAITING_PAYMENT'].includes(registration.status)
    && ['PENDING', 'REPORTED'].includes(registration.paymentStatus);
}

/**
 * The declined last attempt (`REJECTED` or `CANCELLED`) of a registration, or the ticket that shows it, that still
 * awaits its online payment: the person sees the payment was declined instead of "pending", and can pay again.
 */
export function declinedPaymentAttempt(
  registration: Parameters<typeof canStartOnlinePayment>[0] & { lastPaymentAttemptStatus: EventPaymentAttemptStatus | null },
): 'REJECTED' | 'CANCELLED' | null {
  const attempt = registration.lastPaymentAttemptStatus;
  return (attempt === 'REJECTED' || attempt === 'CANCELLED') && canStartOnlinePayment(registration) ? attempt : null;
}

/**
 * A confirmed admission paid through the payment provider is refunded only with the organizer's
 * authorization (backend `PAID_REGISTRATION_REQUIRES_ORGANIZER`): the attendee contacts them instead.
 */
export function cancellationRequiresOrganizer(registration: EventRegistration): boolean {
  return registration.status === 'CONFIRMED'
    && Boolean(registration.externallyManagedPayment)
    && registration.paymentStatus === 'APPROVED';
}

/** The attendee can still leave a registration that is not already closed nor paid through the provider. */
export function canCancelRegistration(registration: EventRegistration): boolean {
  return !['CANCELLED', 'EXPIRED', 'REJECTED'].includes(registration.status)
    && !cancellationRequiresOrganizer(registration);
}
