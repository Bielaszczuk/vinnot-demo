package com.vinnot.ai.application.service;

import com.vinnot.ai.application.config.AiProviderAdmissionPolicy;
import com.vinnot.ai.application.port.out.AiGenerationLeasePort;
import com.vinnot.ai.application.port.out.AiSpendingLedgerPort;
import com.vinnot.shared.application.exception.ExternalServiceUnavailableException;
import com.vinnot.shared.application.port.AiProviderAdmissionPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

/** Distributed, fail-fast admission using the same lease port as generation coordination. */
@Service
public class AiProviderAdmissionService implements AiProviderAdmissionPort {

    private static final Logger LOG = LoggerFactory.getLogger(AiProviderAdmissionService.class);
    private static final Duration INTERACTIVE_POLL = Duration.ofMillis(200);
    private static final String SLOT_PREFIX = "provider-capacity:";
    /** The single lane of optional low-priority work; it never shares a slot with profiles or comparisons. */
    static final String LOW_PRIORITY_LANE = SLOT_PREFIX + "low-priority";
    private final AiGenerationLeasePort leases;
    private final AiSpendingLedgerPort ledger;
    private final AiProviderAdmissionPolicy policy;
    private final Clock clock;

    @Autowired
    public AiProviderAdmissionService(AiGenerationLeasePort leases, AiSpendingLedgerPort ledger,
            AiProviderAdmissionPolicy policy) {
        this(leases, ledger, policy, Clock.systemUTC());
    }

    AiProviderAdmissionService(AiGenerationLeasePort leases, AiSpendingLedgerPort ledger,
            AiProviderAdmissionPolicy policy, Clock clock) {
        this.leases = leases;
        this.ledger = ledger;
        this.policy = policy;
        this.clock = clock;
    }

    @Override
    public Permit acquire(String model, BigDecimal maximumCostUsd) {
        requirePaidCalls();
        return tryAcquire(backgroundSlotOrder(), model, maximumCostUsd)
                .orElseThrow(AiProviderAdmissionService::capacityExceeded);
    }

    /**
     * Optional work (#563 catalog suggestions) takes one dedicated lane cluster-wide: at most one such call is in
     * flight at a time, on top of the shared slots, so it can never make a profile or comparison fail for capacity.
     */
    @Override
    public Permit acquireLowPriority(String model, BigDecimal maximumCostUsd) {
        requirePaidCalls();
        return tryAcquire(List.of(LOW_PRIORITY_LANE), model, maximumCostUsd)
                .orElseThrow(AiProviderAdmissionService::capacityExceeded);
    }

    @Override
    public Permit acquireInteractive(String model, BigDecimal maximumCostUsd, Duration wait) {
        requirePaidCalls();
        Duration allowed = wait.compareTo(policy.interactiveWait()) < 0 ? wait : policy.interactiveWait();
        long until = System.nanoTime() + Math.max(0, allowed.toNanos());
        List<String> slots = interactiveSlotOrder();
        while (true) {
            Optional<Permit> permit = tryAcquire(slots, model, maximumCostUsd);
            if (permit.isPresent()) {
                return permit.get();
            }
            long left = until - System.nanoTime();
            if (left <= 0 || !pause(Math.min(left, INTERACTIVE_POLL.toNanos()))) {
                throw capacityExceeded();
            }
        }
    }

    private Optional<Permit> tryAcquire(List<String> slots, String model, BigDecimal maximumCostUsd) {
        try {
            for (String slot : slots) {
                var lease = leases.tryAcquire(slot, policy.leaseDuration());
                if (lease.isPresent()) {
                    return Optional.of(reserve(lease.get(), model, maximumCostUsd));
                }
            }
            return Optional.empty();
        } catch (AiSpendingLedgerPort.BudgetExceededException exception) {
            throw unavailable("AI_BUDGET_EXHAUSTED", "The AI budget has been reached", exception);
        } catch (RuntimeException exception) {
            throw unavailable("AI_ADMISSION_UNAVAILABLE", "AI admission is temporarily unavailable", exception);
        }
    }

    private List<String> backgroundSlotOrder() {
        return IntStream.range(0, policy.backgroundSlots()).mapToObj(slot -> SLOT_PREFIX + slot).toList();
    }

    /** The kept slot first, so a scan leaves the shared slots to background work when it can. */
    private List<String> interactiveSlotOrder() {
        List<String> slots = new ArrayList<>();
        IntStream.range(policy.backgroundSlots(), policy.maximumConcurrentRequests())
                .forEach(slot -> slots.add(SLOT_PREFIX + slot));
        slots.addAll(backgroundSlotOrder());
        return List.copyOf(slots);
    }

    private void requirePaidCalls() {
        if (!policy.paidCallsEnabled()) {
            throw unavailable("AI_PAID_CALLS_PAUSED", "New AI requests are temporarily paused", null);
        }
    }

    private static boolean pause(long nanos) {
        try {
            TimeUnit.NANOSECONDS.sleep(nanos);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static ExternalServiceUnavailableException capacityExceeded() {
        return new ExternalServiceUnavailableException("AI_CAPACITY_EXCEEDED", "AI is busy. Please try again shortly",
                null);
    }

    private Permit reserve(AiGenerationLeasePort.Lease lease, String model, BigDecimal maximumCostUsd) {
        try {
            LocalDate today = LocalDate.now(clock);
            var windows = new ArrayList<AiSpendingLedgerPort.Window>();
            windows.add(new AiSpendingLedgerPort.Window(monthWindowKey(today), policy.monthlyLimitUsd()));
            if (policy.dailyLimitUsd().signum() > 0) {
                windows.add(new AiSpendingLedgerPort.Window("day:" + today, policy.dailyLimitUsd()));
            }
            var reservation = ledger.reserve(model, maximumCostUsd, windows);
            return new Permit(reservation, lease.key(), lease.ownerId());
        } catch (RuntimeException exception) {
            release(lease);
            throw exception;
        }
    }

    /** Ledger key of the monthly spending window that contains the given day. */
    static String monthWindowKey(LocalDate day) {
        return "month:" + YearMonth.from(day);
    }

    @Override
    public void complete(Permit permit, Optional<BigDecimal> observedCostUsd) {
        try {
            ledger.complete(permit.reservationId(), observedCostUsd);
        } catch (RuntimeException exception) {
            // The durable reservation remains charged until operational reconciliation.
            LOG.error("AI spending reconciliation unavailable: {}", exception.getClass().getSimpleName());
        } finally {
            release(new AiGenerationLeasePort.Lease(permit.leaseKey(), permit.leaseOwnerId()));
        }
    }

    private void release(AiGenerationLeasePort.Lease lease) {
        try {
            leases.release(lease);
        } catch (RuntimeException exception) {
            LOG.error("AI capacity release unavailable; lease expires automatically: {}",
                    exception.getClass().getSimpleName());
        }
    }

    private ExternalServiceUnavailableException unavailable(String code, String message, Throwable cause) {
        return new ExternalServiceUnavailableException(code, message, cause);
    }
}
