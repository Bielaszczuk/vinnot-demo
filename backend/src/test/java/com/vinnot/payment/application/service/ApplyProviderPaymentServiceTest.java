package com.vinnot.payment.application.service;

import com.vinnot.event.application.port.out.*;
import com.vinnot.event.domain.model.Event;
import com.vinnot.event.domain.model.EventRegistration;
import com.vinnot.event.domain.valueobject.EventCapacity;
import com.vinnot.event.domain.valueobject.EventDateRange;
import com.vinnot.event.domain.valueobject.EventPaymentStatus;
import com.vinnot.event.domain.valueobject.EventRegistrationStatus;
import com.vinnot.event.domain.valueobject.EventStatus;
import com.vinnot.event.domain.valueobject.EventType;
import com.vinnot.payment.application.port.out.*;
import com.vinnot.payment.domain.model.*;
import com.vinnot.payment.domain.valueobject.CommissionPolicy;
import com.vinnot.payment.domain.valueobject.TicketPaymentQuote;
import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.Optional;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class ApplyProviderPaymentServiceTest {
    @Test void untrustedMoneyRecipientEnvironmentAndReferenceCannotReachPersistence() {
        var events = mock(EventRepositoryPort.class);
        var registrations = mock(EventRegistrationRepositoryPort.class);
        var ledger = mock(PaymentLedger.class);
        var refunds = mock(RefundStore.class);
        var queue = mock(PaymentReconciliationQueue.class);
        var eligibility = mock(CheckoutEligibility.class);
        var now = Instant.now();
        var s = new CheckoutSnapshot(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "123", "Cata", new TicketPaymentQuote(new BigDecimal("10000"), 1, "ARS", CommissionPolicy.DEFAULT), now.plusSeconds(600));
        var service = new ApplyProviderPaymentService(events, registrations, ledger, refunds, queue, eligibility, Clock.systemUTC(),
                mock(PaymentNoticeService.class));
        var claim = new ReconciliationClaim(s.id(), UUID.randomUUID(), 1);
        for (var p : new ProviderPayment[]{
                payment(s.id(), "123", false, "10000", "ARS", "300", now),
                payment(UUID.randomUUID(), "123", true, "10000", "ARS", "300", now),
                payment(s.id(), "456", true, "10000", "ARS", "300", now),
                payment(s.id(), "123", true, "10001", "ARS", "300", now),
                payment(s.id(), "123", true, "10000", "USD", "300", now),
                payment(s.id(), "123", true, "10000", "ARS", "299", now)}) {
            assertThatThrownBy(() -> service.apply(s, p, claim)).isInstanceOf(IllegalArgumentException.class);
        }
        verifyNoInteractions(events, registrations, ledger, refunds, queue, eligibility);
    }

    /** The buyer deleted the account: the registration is gone, the event and the organizer remain. */
    private static final class Unlinked {
        final EventRepositoryPort events = mock(EventRepositoryPort.class);
        final EventRegistrationRepositoryPort registrations = mock(EventRegistrationRepositoryPort.class);
        final PaymentLedger ledger = mock(PaymentLedger.class);
        final RefundStore refunds = mock(RefundStore.class);
        final PaymentReconciliationQueue queue = mock(PaymentReconciliationQueue.class);
        final CheckoutEligibility eligibility = mock(CheckoutEligibility.class);
        final PaymentNoticeService notices = mock(PaymentNoticeService.class);
        final Instant now = Instant.parse("2026-10-29T12:00:00Z");
        final CheckoutSnapshot snapshot = new CheckoutSnapshot(UUID.randomUUID(), null, UUID.randomUUID(), null, UUID.randomUUID(),
                "123", "Cata", new TicketPaymentQuote(new BigDecimal("10000"), 1, "ARS", CommissionPolicy.DEFAULT), now.plusSeconds(600));
        final ReconciliationClaim claim = new ReconciliationClaim(snapshot.id(), UUID.randomUUID(), 1);
        final ApplyProviderPaymentService service = new ApplyProviderPaymentService(events, registrations, ledger, refunds, queue,
                eligibility, Clock.fixed(now, ZoneOffset.UTC), notices);

        ProviderPayment payment(ProviderPayment.Status status, String refunded, Instant updated) {
            return new ProviderPayment("1", snapshot.id(), "123", true, new BigDecimal("10000"), "ARS", new BigDecimal("300"),
                    new BigDecimal(refunded), status, updated, now.minusSeconds(60));
        }
        void untouchedTicketsAndCapacity() {
            verifyNoInteractions(events, registrations, eligibility);
            verify(notices, never()).receipt(any(), any());
        }
    }

    @Test void anApprovedPaymentNeverCreditedIsRefundedWhenTheBuyerAccountNoLongerExists() {
        var u = new Unlinked();
        var approved = u.payment(ProviderPayment.Status.APPROVED, "0", u.now);
        when(u.ledger.find("1")).thenReturn(Optional.empty());
        when(u.ledger.creditedPayment(u.snapshot.id())).thenReturn(Optional.empty());
        when(u.refunds.requireRefund(u.snapshot.id(), "1", approved.amount())).thenReturn(true);

        u.service.apply(u.snapshot, approved, u.claim);

        verify(u.queue).requireLease(u.claim, u.now);
        verify(u.notices).refundRequested(u.snapshot, approved);
        verify(u.ledger).save(new PaymentLedger.Entry(approved, false, false));
        verify(u.refunds).reconcile("1", false, false);
        u.untouchedTicketsAndCapacity();
    }

    @Test void aCreditedPaymentIsKeptAsItIsAndAnExistingRefundIsNotAnnouncedAgain() {
        var u = new Unlinked();
        var approved = u.payment(ProviderPayment.Status.APPROVED, "0", u.now);
        when(u.ledger.find("1")).thenReturn(Optional.of(new PaymentLedger.Entry(approved, true, false)));
        when(u.ledger.creditedPayment(u.snapshot.id())).thenReturn(Optional.of("1"));
        when(u.refunds.requireRefund(any(), any(), any())).thenReturn(false);

        u.service.apply(u.snapshot, approved, u.claim);
        verify(u.ledger).save(new PaymentLedger.Entry(approved, true, false));
        verify(u.refunds, never()).requireRefund(any(), any(), any());

        // A second payment for the same checkout has nothing to credit and goes back; a refund already required stays silent.
        var second = new ProviderPayment("2", u.snapshot.id(), "123", true, new BigDecimal("10000"), "ARS", new BigDecimal("300"),
                BigDecimal.ZERO, ProviderPayment.Status.APPROVED, u.now, u.now.minusSeconds(60));
        when(u.ledger.find("2")).thenReturn(Optional.empty());
        u.service.apply(u.snapshot, second, u.claim);
        verify(u.refunds).requireRefund(u.snapshot.id(), "2", second.amount());
        verify(u.ledger).save(new PaymentLedger.Entry(second, false, false));
        verifyNoInteractions(u.notices);
        u.untouchedTicketsAndCapacity();
    }

    @Test void reversalsAreRecordedAndAnnouncedWithoutTheRegistration() {
        var u = new Unlinked();
        var approved = u.payment(ProviderPayment.Status.APPROVED, "0", u.now.minusSeconds(30));
        when(u.ledger.creditedPayment(u.snapshot.id())).thenReturn(Optional.of("1"));
        when(u.ledger.find("1")).thenReturn(Optional.of(new PaymentLedger.Entry(approved, true, false)));

        var partial = u.payment(ProviderPayment.Status.APPROVED, "2500", u.now.minusSeconds(20));
        u.service.apply(u.snapshot, partial, u.claim);
        verify(u.notices).refunded(u.snapshot, partial);
        verify(u.ledger).save(new PaymentLedger.Entry(partial, true, true));
        verify(u.refunds).reconcile("1", false, true);

        var full = u.payment(ProviderPayment.Status.REFUNDED, "10000", u.now.minusSeconds(10));
        u.service.apply(u.snapshot, full, u.claim);
        verify(u.ledger).save(new PaymentLedger.Entry(full, true, false));
        verify(u.refunds).reconcile("1", true, false);

        var chargeback = u.payment(ProviderPayment.Status.CHARGED_BACK, "0", u.now);
        u.service.apply(u.snapshot, chargeback, u.claim);
        verify(u.notices).chargeback(u.snapshot, chargeback);
        verify(u.ledger).save(new PaymentLedger.Entry(chargeback, true, false));
        verify(u.refunds, never()).requireRefund(any(), any(), any());
        u.untouchedTicketsAndCapacity();
    }

    @Test void staleOrForeignEvidenceIsNeverRecordedForAnUnlinkedCheckout() {
        var u = new Unlinked();
        var current = u.payment(ProviderPayment.Status.APPROVED, "0", u.now);
        when(u.ledger.find("1")).thenReturn(Optional.of(new PaymentLedger.Entry(current, true, false)));
        u.service.apply(u.snapshot, u.payment(ProviderPayment.Status.PENDING, "0", u.now.minusSeconds(1)), u.claim);
        verify(u.ledger, never()).save(any());

        var foreign = new ProviderPayment("1", UUID.randomUUID(), "123", true, new BigDecimal("10000"), "ARS", new BigDecimal("300"),
                BigDecimal.ZERO, ProviderPayment.Status.APPROVED, u.now, u.now);
        when(u.ledger.find("1")).thenReturn(Optional.of(new PaymentLedger.Entry(foreign, true, false)));
        assertThatThrownBy(() -> u.service.apply(u.snapshot, current, u.claim)).isInstanceOf(IllegalArgumentException.class);
        var otherClaim = new ReconciliationClaim(UUID.randomUUID(), UUID.randomUUID(), 1);
        assertThatThrownBy(() -> u.service.apply(u.snapshot, current, otherClaim)).isInstanceOf(IllegalArgumentException.class);
        verify(u.ledger, never()).save(any());
        verifyNoInteractions(u.refunds, u.notices);
        u.untouchedTicketsAndCapacity();
    }

    /** A paid hold that ended at {@code deadline}; its payment is processed five minutes later (late notice or reconciliation). */
    private static final class LateSettlement {
        final EventRepositoryPort events = mock(EventRepositoryPort.class);
        final EventRegistrationRepositoryPort registrations = mock(EventRegistrationRepositoryPort.class);
        final PaymentLedger ledger = mock(PaymentLedger.class);
        final RefundStore refunds = mock(RefundStore.class);
        final PaymentReconciliationQueue queue = mock(PaymentReconciliationQueue.class);
        final CheckoutEligibility eligibility = mock(CheckoutEligibility.class);
        final PaymentNoticeService notices = mock(PaymentNoticeService.class);
        final Instant deadline = Instant.parse("2026-11-13T12:00:00Z");
        final Instant processed = deadline.plusSeconds(300);
        final UUID eventId = UUID.randomUUID(), registrationId = UUID.randomUUID(), buyerId = UUID.randomUUID(), organizerId = UUID.randomUUID();
        final CheckoutSnapshot snapshot = new CheckoutSnapshot(UUID.randomUUID(), registrationId, eventId, buyerId, organizerId,
                "123", "Cata", new TicketPaymentQuote(new BigDecimal("10000"), 2, "ARS", CommissionPolicy.DEFAULT), deadline);
        final ReconciliationClaim claim = new ReconciliationClaim(snapshot.id(), UUID.randomUUID(), 1);
        final ApplyProviderPaymentService service = new ApplyProviderPaymentService(events, registrations, ledger, refunds, queue,
                eligibility, Clock.fixed(processed, ZoneOffset.UTC), notices);
        final Event event;
        final EventRegistration registration;

        LateSettlement(EventRegistrationStatus status, EventCapacity capacity) {
            event = Event.builder().id(eventId).eventType(EventType.TASTING).organizerId(organizerId).title("Cata")
                    .price(new BigDecimal("10000")).status(EventStatus.PUBLISHED).capacity(capacity)
                    .dateRange(EventDateRange.of(deadline.plusSeconds(86400), deadline.plusSeconds(90000))).build();
            registration = EventRegistration.builder().id(registrationId).eventId(eventId).userId(buyerId)
                    .createdAt(deadline.minusSeconds(600)).updatedAt(deadline.minusSeconds(600)).attendeeCount(2)
                    .totalAmount(new BigDecimal("20000")).currency("ARS").expiresAt(deadline).status(status)
                    .paymentStatus(EventPaymentStatus.PENDING).externallyManagedPayment(true).build();
            when(events.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
            when(registrations.findByIdForUpdate(registrationId)).thenReturn(Optional.of(registration));
            when(ledger.find("1")).thenReturn(Optional.empty());
            when(ledger.creditedPayment(snapshot.id())).thenReturn(Optional.empty());
            when(refunds.requireRefund(any(), any(), any())).thenReturn(true);
        }

        ProviderPayment approvedAt(Instant approvedAt) {
            return new ProviderPayment("1", snapshot.id(), "123", true, new BigDecimal("20000"), "ARS", new BigDecimal("600"),
                    BigDecimal.ZERO, ProviderPayment.Status.APPROVED, processed, approvedAt);
        }

        void assertCapacity(int current, int held) {
            assertThat(event.getCapacity().getCurrentAttendees()).isEqualTo(current);
            assertThat(event.getCapacity().getHeldAttendees()).isEqualTo(held);
        }

        void assertConfirmed(ProviderPayment payment) {
            verify(eligibility).verifyApproval(snapshot, payment.approvedAt());
            assertThat(registration.getStatus()).isEqualTo(EventRegistrationStatus.CONFIRMED);
            assertThat(registration.getPaymentStatus()).isEqualTo(EventPaymentStatus.APPROVED);
            assertThat(registration.getConfirmedAt()).isEqualTo(processed);
            assertCapacity(2, 0);
            verify(ledger).save(new PaymentLedger.Entry(payment, true, false));
            verify(notices).receipt(snapshot, payment);
            verify(refunds, never()).requireRefund(any(), any(), any());
            verify(events).save(event);
            verify(registrations).save(registration);
        }
    }

    @Test void aPaymentApprovedBeforeTheHoldEndedConfirmsTheHeldRegistrationWhenItIsProcessedLate() {
        var late = new LateSettlement(EventRegistrationStatus.AWAITING_PAYMENT, EventCapacity.of(2, 0, 2));
        var payment = late.approvedAt(late.deadline.minusSeconds(30));

        late.service.apply(late.snapshot, payment, late.claim);

        late.assertConfirmed(payment);
    }

    @Test void aPaymentApprovedBeforeTheHoldEndedReadmitsTheExpiredRegistrationWhileSpotsAreFree() {
        var late = new LateSettlement(EventRegistrationStatus.EXPIRED, EventCapacity.of(2, 0, 0));
        var payment = late.approvedAt(late.deadline.minusSeconds(30));

        late.service.apply(late.snapshot, payment, late.claim);

        late.assertConfirmed(payment);
    }

    @Test void aPaymentApprovedBeforeTheHoldEndedIsRefundedWhenItsReleasedSpotsWereTaken() {
        var late = new LateSettlement(EventRegistrationStatus.EXPIRED, EventCapacity.of(2, 0, 2));
        var payment = late.approvedAt(late.deadline.minusSeconds(30));
        doThrow(new BusinessRuleViolationException("PAYMENT_RESERVATION_UNAVAILABLE", "Taken"))
                .when(late.eligibility).verifyApproval(late.snapshot, payment.approvedAt());

        late.service.apply(late.snapshot, payment, late.claim);

        assertThat(late.registration.getStatus()).isEqualTo(EventRegistrationStatus.EXPIRED);
        assertThat(late.registration.getPaymentStatus()).isEqualTo(EventPaymentStatus.PENDING);
        late.assertCapacity(0, 2);
        verify(late.refunds).requireRefund(late.snapshot.id(), "1", payment.amount());
        verify(late.notices).refundRequested(late.snapshot, payment);
        verify(late.notices, never()).receipt(any(), any());
        verify(late.ledger).save(new PaymentLedger.Entry(payment, false, false));
    }

    /**
     * The checkout dispatch hands out a stored link without rechecking the reservation, so a buyer can pay for a
     * registration cancelled after the link was created. That payment, approved in time, finds the reservation no
     * longer eligible (verifyApproval rejects a cancelled registration, see EventCheckoutReservationServiceTest) and
     * goes back: no ticket, no capacity, a refund and its notice.
     */
    @Test void aPaymentForARegistrationCancelledAfterItsCheckoutLinkWasCreatedIsRefunded() {
        var late = new LateSettlement(EventRegistrationStatus.CANCELLED, EventCapacity.of(2, 0, 0));
        var payment = late.approvedAt(late.deadline.minusSeconds(120));
        doThrow(new BusinessRuleViolationException("PAYMENT_RESERVATION_UNAVAILABLE", "Cancelled"))
                .when(late.eligibility).verifyApproval(late.snapshot, payment.approvedAt());

        late.service.apply(late.snapshot, payment, late.claim);

        assertThat(late.registration.getStatus()).isEqualTo(EventRegistrationStatus.CANCELLED);
        assertThat(late.registration.getPaymentStatus()).isEqualTo(EventPaymentStatus.PENDING);
        late.assertCapacity(0, 0);
        verify(late.refunds).requireRefund(late.snapshot.id(), "1", payment.amount());
        verify(late.notices).refundRequested(late.snapshot, payment);
        verify(late.notices, never()).receipt(any(), any());
        verify(late.ledger).save(new PaymentLedger.Entry(payment, false, false));
    }

    @Test void aPaymentApprovedAtOrAfterTheDeadlineIsRefundedWithoutAskingForTheReservation() {
        for (long offset : new long[]{0, 1}) {
            var late = new LateSettlement(EventRegistrationStatus.AWAITING_PAYMENT, EventCapacity.of(2, 0, 2));
            var payment = late.approvedAt(late.deadline.plusSeconds(offset));

            late.service.apply(late.snapshot, payment, late.claim);

            verifyNoInteractions(late.eligibility);
            assertThat(late.registration.getStatus()).isEqualTo(EventRegistrationStatus.CANCELLED);
            late.assertCapacity(0, 0);
            verify(late.notices).refundRequested(late.snapshot, payment);
            verify(late.ledger).save(new PaymentLedger.Entry(payment, false, false));
        }
    }

    @Test void aReplayedLateApprovalNeverMovesCapacityOrSendsAnotherReceipt() {
        var late = new LateSettlement(EventRegistrationStatus.EXPIRED, EventCapacity.of(2, 0, 0));
        var payment = late.approvedAt(late.deadline.minusSeconds(30));
        late.service.apply(late.snapshot, payment, late.claim);
        when(late.ledger.find("1")).thenReturn(Optional.of(new PaymentLedger.Entry(payment, true, false)));
        when(late.ledger.creditedPayment(late.snapshot.id())).thenReturn(Optional.of("1"));

        late.service.apply(late.snapshot, payment, late.claim);

        late.assertCapacity(2, 0);
        assertThat(late.registration.getStatus()).isEqualTo(EventRegistrationStatus.CONFIRMED);
        verify(late.eligibility, times(1)).verifyApproval(any(), any());
        verify(late.notices, times(1)).receipt(late.snapshot, payment);
        verify(late.refunds, never()).requireRefund(any(), any(), any());
        verify(late.ledger, times(2)).save(new PaymentLedger.Entry(payment, true, false));
    }

    private ProviderPayment payment(UUID attempt, String seller, boolean testAccountVerified, String amount, String currency, String fee, Instant now) {
        return new ProviderPayment("1", attempt, seller, testAccountVerified, new BigDecimal(amount), currency, new BigDecimal(fee), BigDecimal.ZERO,
                ProviderPayment.Status.APPROVED, now, now);
    }
}
