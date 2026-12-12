import {
  allowedRegistrationActions, canCancelRegistration, canRegisterAgain, canStartOnlinePayment, declinedPaymentAttempt, isPaidAdmission,
  organizerNoteKey, registrationAvailability, takenSpots,
  registrationStatusTone, registrationSubmitKey, registrationSuccessKey,
} from './eventRegistrationActions';
import type { Event, EventRegistration } from './event.types';

describe('organizer payment actions', () => {
  it('prevents manual payment approval for provider-managed reservations', () => {
    expect(allowedRegistrationActions({ status: 'AWAITING_PAYMENT', externallyManagedPayment: true } as EventRegistration)).toEqual(['REJECT']);
    expect(allowedRegistrationActions({ status: 'REQUESTED', totalAmount: 100, externallyManagedPayment: true } as EventRegistration)).not.toContain('CONFIRM_PAY_AT_VENUE');
  });
  it('blocks manual handling even for legacy reservations', () => {
    expect(allowedRegistrationActions({ status: 'AWAITING_PAYMENT' } as EventRegistration)).not.toContain('APPROVE_PAYMENT');
    expect(allowedRegistrationActions({ status: 'REQUESTED', totalAmount: 100 } as EventRegistration)).not.toContain('CONFIRM_PAY_AT_VENUE');
  });
  it.each([
    ['WAITLISTED', ['APPROVE', 'REJECT']],
    ['REQUESTED', ['APPROVE', 'WAITLIST', 'REJECT']],
    ['AWAITING_ATTENDEE_CONFIRMATION', ['REJECT']],
    ['CONFIRMED', []],
  ])('preserves %s actions', (status, expected) => {
    expect(allowedRegistrationActions({ status } as EventRegistration)).toEqual(expected);
  });
});

it.each(['CANCELLED', 'EXPIRED', 'REJECTED'])('allows a new registration after %s', status => {
  expect(canRegisterAgain({ status } as EventRegistration)).toBe(true);
});
it('only offers checkout for unpaid reservations, including legacy requests', () => {
  expect(canRegisterAgain({ status: 'CONFIRMED' } as EventRegistration)).toBe(false);
  expect(canStartOnlinePayment({ status: 'REQUESTED', paymentStatus: 'PENDING', totalAmount: 50 } as EventRegistration)).toBe(true);
  expect(canStartOnlinePayment({ status: 'AWAITING_PAYMENT', paymentStatus: 'REPORTED', totalAmount: 50 } as EventRegistration)).toBe(true);
  expect(canStartOnlinePayment({ status: 'CONFIRMED', paymentStatus: 'APPROVED', totalAmount: 50 } as EventRegistration)).toBe(false);
  expect(canStartOnlinePayment({ status: 'AWAITING_PAYMENT', paymentStatus: 'PENDING', totalAmount: 0 } as EventRegistration)).toBe(false);
});

describe('registration availability', () => {
  const event = (overrides: Partial<Event>) => ({ status: 'PUBLISHED', availableSpots: 10, isAvailable: true, ...overrides } as Event);
  it('keeps open events open', () => {
    expect(registrationAvailability(event({}))).toBe('open');
  });
  it.each([
    [{ status: 'SOLD_OUT' as const, isAvailable: false }],
    [{ availableSpots: 0, isAvailable: false }],
  ])('reports sold out only when capacity is full (%o)', overrides => {
    expect(registrationAvailability(event(overrides))).toBe('soldOut');
  });
  it('reports closed registration when the event is unavailable with spots left', () => {
    expect(registrationAvailability(event({ isAvailable: false }))).toBe('closed');
    expect(registrationAvailability(event({ isAvailable: false, availableSpots: null }))).toBe('closed');
  });
});

describe('registration status tone', () => {
  it.each([
    ['CONFIRMED', 'positive'],
    ['REQUESTED', 'pending'],
    ['AWAITING_PAYMENT', 'pending'],
    ['AWAITING_ATTENDEE_CONFIRMATION', 'pending'],
    ['WAITLISTED', 'pending'],
    ['REJECTED', 'negative'],
    ['CANCELLED', 'negative'],
    ['EXPIRED', 'negative'],
  ] as const)('maps %s to %s', (status, tone) => {
    expect(registrationStatusTone(status)).toBe(tone);
  });
});

describe('registration success feedback', () => {
  it.each([
    ['CONFIRMED', 'eventBooking.registered.CONFIRMED'],
    ['REQUESTED', 'eventBooking.registered.REQUESTED'],
    ['WAITLISTED', 'eventBooking.registered.WAITLISTED'],
  ] as const)('announces %s with its own message', (status, key) => {
    expect(registrationSuccessKey(status)).toBe(key);
  });
  it.each(['AWAITING_PAYMENT', 'AWAITING_ATTENDEE_CONFIRMATION', 'REJECTED', 'CANCELLED', 'EXPIRED'] as const)(
    'shows no success message for %s', status => {
      expect(registrationSuccessKey(status)).toBeNull();
    });
});

describe('registration submit label', () => {
  const event = (price: number | null, approvalMode: 'MANUAL' | 'AUTOMATIC') =>
    ({ price, registration: { approvalMode } } as Event);
  it('asks to send a request only for manual approval', () => {
    expect(registrationSubmitKey(event(null, 'MANUAL'))).toBe('eventBooking.submit');
    expect(registrationSubmitKey(event(null, 'AUTOMATIC'))).toBe('eventBooking.confirmRegistration');
  });
  it('keeps the payment label for paid events', () => {
    expect(registrationSubmitKey(event(1500, 'MANUAL'))).toBe('eventBooking.continueToPayment');
    expect(registrationSubmitKey(event(1500, 'AUTOMATIC'))).toBe('eventBooking.continueToPayment');
  });
});

describe('attendee cancellation and organizer notes (#556)', () => {
  it('never offers to cancel a confirmed, provider-verified paid admission', () => {
    const paid = { status: 'CONFIRMED', externallyManagedPayment: true, paymentStatus: 'APPROVED' } as EventRegistration;
    expect(canCancelRegistration(paid)).toBe(false);
    expect(isPaidAdmission(paid)).toBe(true);
  });

  it('still offers to cancel free, pending and unpaid registrations, and nothing that ended', () => {
    expect(canCancelRegistration({ status: 'CONFIRMED', paymentStatus: 'NOT_REQUIRED' } as EventRegistration)).toBe(true);
    expect(canCancelRegistration({ status: 'AWAITING_PAYMENT', externallyManagedPayment: true, paymentStatus: 'PENDING' } as EventRegistration)).toBe(true);
    expect(canCancelRegistration({ status: 'REQUESTED' } as EventRegistration)).toBe(true);
    expect(canCancelRegistration({ status: 'CANCELLED' } as EventRegistration)).toBe(false);
  });

  it('translates the preset organizer reason by the registration status', () => {
    expect(organizerNoteKey({ status: 'REJECTED', organizerNoteCode: 'EVENT_FULL' }))
      .toBe('events.registrationManager.reasons.REJECT.EVENT_FULL');
    expect(organizerNoteKey({ status: 'WAITLISTED', organizerNoteCode: 'GROUP_EXCEEDS_CAPACITY' }))
      .toBe('events.registrationManager.reasons.WAITLIST.GROUP_EXCEEDS_CAPACITY');
    expect(organizerNoteKey({ status: 'CONFIRMED', organizerNoteCode: 'EVENT_FULL' })).toBeNull();
    expect(organizerNoteKey({ status: 'REJECTED', organizerNoteCode: null })).toBeNull();
  });

  it('counts held spots as taken', () => {
    expect(takenSpots({ maxAttendees: 2, currentAttendees: 0, heldAttendees: 2, availableSpots: 0 })).toBe(2);
    expect(takenSpots({ maxAttendees: null, currentAttendees: 3, heldAttendees: 1, availableSpots: null })).toBe(4);
  });
});

describe('declined payment attempt', () => {
  const awaiting = { status: 'AWAITING_PAYMENT', paymentStatus: 'PENDING', totalAmount: 50 };
  it.each(['REJECTED', 'CANCELLED'] as const)('reports a %s last attempt while the registration still awaits payment', (attempt) => {
    expect(declinedPaymentAttempt({ ...awaiting, lastPaymentAttemptStatus: attempt })).toBe(attempt);
    expect(declinedPaymentAttempt({ ...awaiting, status: 'REQUESTED', lastPaymentAttemptStatus: attempt })).toBe(attempt);
  });
  it('reports nothing without a declined attempt or once the registration no longer awaits payment', () => {
    expect(declinedPaymentAttempt({ ...awaiting, lastPaymentAttemptStatus: null })).toBeNull();
    expect(declinedPaymentAttempt({ ...awaiting, lastPaymentAttemptStatus: 'PENDING' })).toBeNull();
    expect(declinedPaymentAttempt({ status: 'EXPIRED', paymentStatus: 'PENDING', totalAmount: 50, lastPaymentAttemptStatus: 'REJECTED' })).toBeNull();
    expect(declinedPaymentAttempt({ status: 'CONFIRMED', paymentStatus: 'APPROVED', totalAmount: 50, lastPaymentAttemptStatus: 'REJECTED' })).toBeNull();
  });
});
