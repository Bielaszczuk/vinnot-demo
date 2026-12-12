import { describe, expect, it } from 'vitest';
import { allowedRegistrationActions, canCancelRegistration, canRegisterAgain, canStartOnlinePayment, cancellationRequiresOrganizer, declinedPaymentAttempt } from './eventRegistrationActions';
import type { EventRegistration } from './event.types';

describe('organizer payment actions', () => {
  it('prevents manual payment approval for provider-managed reservations', () => {
    expect(allowedRegistrationActions({ status: 'AWAITING_PAYMENT', externallyManagedPayment: true } as EventRegistration)).toEqual(['REJECT']);
    expect(allowedRegistrationActions({ status: 'REQUESTED', totalAmount: 100, externallyManagedPayment: true } as EventRegistration)).toEqual(['REJECT']);
  });
  it('blocks manual handling even for legacy reservations', () => {
    expect(allowedRegistrationActions({ status: 'AWAITING_PAYMENT' } as EventRegistration)).toEqual(['REJECT']);
    expect(allowedRegistrationActions({ status: 'REQUESTED', totalAmount: 100 } as EventRegistration)).toEqual(['REJECT']);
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

it('leaves a provider-paid confirmed admission to the organizer, and lets other open registrations be cancelled', () => {
  const paid = { status: 'CONFIRMED', paymentStatus: 'APPROVED', externallyManagedPayment: true } as EventRegistration;
  expect(cancellationRequiresOrganizer(paid)).toBe(true);
  expect(canCancelRegistration(paid)).toBe(false);
  expect(canCancelRegistration({ ...paid, externallyManagedPayment: false })).toBe(true);
  expect(canCancelRegistration({ ...paid, paymentStatus: 'PAY_AT_VENUE' })).toBe(true);
  expect(canCancelRegistration({ status: 'AWAITING_PAYMENT', paymentStatus: 'PENDING', externallyManagedPayment: true } as EventRegistration)).toBe(true);
  expect(canCancelRegistration({ status: 'CANCELLED' } as EventRegistration)).toBe(false);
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
    expect(declinedPaymentAttempt({ ...awaiting, lastPaymentAttemptStatus: 'APPROVED' })).toBeNull();
    expect(declinedPaymentAttempt({ status: 'EXPIRED', paymentStatus: 'PENDING', totalAmount: 50, lastPaymentAttemptStatus: 'REJECTED' })).toBeNull();
    expect(declinedPaymentAttempt({ status: 'CONFIRMED', paymentStatus: 'APPROVED', totalAmount: 50, lastPaymentAttemptStatus: 'REJECTED' })).toBeNull();
  });
});
