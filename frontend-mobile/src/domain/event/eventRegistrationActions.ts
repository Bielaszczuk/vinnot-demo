import type { Event, EventPaymentAttemptStatus, EventRegistration, EventRegistrationAction, EventRegistrationStatus } from './event.types';

const ENDED_STATUSES: EventRegistrationStatus[] = ['CANCELLED', 'EXPIRED', 'REJECTED'];

/** Payment confirmation belongs exclusively to the verified provider webhook. */
export function allowedRegistrationActions(registration: EventRegistration): EventRegistrationAction[] {
  if (registration.status === 'WAITLISTED') return ['APPROVE', 'REJECT'];
  if (registration.status === 'REQUESTED') {
    return Number(registration.totalAmount) > 0 ? ['REJECT'] : ['APPROVE', 'WAITLIST', 'REJECT'];
  }
  return ['AWAITING_PAYMENT', 'AWAITING_ATTENDEE_CONFIRMATION'].includes(registration.status) ? ['REJECT'] : [];
}

export function canRegisterAgain(registration: EventRegistration): boolean {
  return ENDED_STATUSES.includes(registration.status);
}

/**
 * The attendee may cancel unless the registration has ended or is a provider-verified paid admission,
 * which only the organizer can cancel and refund (backend `PAID_REGISTRATION_REQUIRES_ORGANIZER`).
 */
export function canCancelRegistration(registration: EventRegistration): boolean {
  if (ENDED_STATUSES.includes(registration.status)) return false;
  return !isPaidAdmission(registration);
}

/** A confirmed, provider-verified paid registration: cancelling and refunding goes through the organizer. */
export function isPaidAdmission(registration: EventRegistration): boolean {
  return registration.status === 'CONFIRMED'
    && registration.externallyManagedPayment === true
    && registration.paymentStatus === 'APPROVED';
}

/**
 * Translation key for the preset reason the organizer picked, read by status: a rejection uses the reject
 * reasons and a waitlist the waitlist ones (the automatic waitlist stores `GROUP_EXCEEDS_CAPACITY`).
 */
export function organizerNoteKey(registration: Pick<EventRegistration, 'status' | 'organizerNoteCode'>): string | null {
  const code = registration.organizerNoteCode;
  if (!code) return null;
  if (registration.status === 'REJECTED') return `events.registrationManager.reasons.REJECT.${code}`;
  if (registration.status === 'WAITLISTED') return `events.registrationManager.reasons.WAITLIST.${code}`;
  return null;
}

/** Places taken out of the capacity: confirmed attendees plus spots held by pending registrations. */
export function takenSpots(event: Pick<Event, 'maxAttendees' | 'currentAttendees' | 'heldAttendees' | 'availableSpots'>): number {
  if (event.maxAttendees && event.availableSpots !== null) return Math.max(0, event.maxAttendees - event.availableSpots);
  return event.currentAttendees + event.heldAttendees;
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

export type RegistrationAvailability = 'open' | 'soldOut' | 'closed';

/** Distinguishes a full event from one whose registration window is closed. */
export function registrationAvailability(
  event: Pick<Event, 'status' | 'availableSpots' | 'isAvailable'>,
): RegistrationAvailability {
  if (event.status === 'SOLD_OUT' || event.availableSpots === 0) return 'soldOut';
  return event.isAvailable ? 'open' : 'closed';
}

export type RegistrationStatusTone = 'positive' | 'pending' | 'negative';

export function registrationStatusTone(status: EventRegistrationStatus): RegistrationStatusTone {
  if (status === 'CONFIRMED') return 'positive';
  return ENDED_STATUSES.includes(status) ? 'negative' : 'pending';
}

/** Feedback after registering; payment-pending and other outcomes get no success message. */
export function registrationSuccessKey(status: EventRegistrationStatus): string | null {
  return ['CONFIRMED', 'REQUESTED', 'WAITLISTED'].includes(status) ? `eventBooking.registered.${status}` : null;
}

export function registrationSubmitKey(event: Pick<Event, 'price' | 'registration'>): string {
  if (event.price) return 'eventBooking.continueToPayment';
  return event.registration.approvalMode === 'AUTOMATIC' ? 'eventBooking.confirmRegistration' : 'eventBooking.submit';
}
