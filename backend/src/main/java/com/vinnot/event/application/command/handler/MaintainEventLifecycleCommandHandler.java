package com.vinnot.event.application.command.handler;

import com.vinnot.event.application.port.in.MaintainEventLifecycleUseCase;
import com.vinnot.event.application.port.out.EventRegistrationRepositoryPort;
import com.vinnot.event.application.port.out.EventRepositoryPort;
import com.vinnot.event.domain.model.EventRegistration;
import com.vinnot.shared.domain.exception.DomainException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import com.vinnot.event.application.service.EventHoldExpirationService;

@Service
@RequiredArgsConstructor
public class MaintainEventLifecycleCommandHandler implements MaintainEventLifecycleUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(MaintainEventLifecycleCommandHandler.class);
    private static final int EXPIRATION_BATCH_SIZE = 200;
    /** Consecutive failures outside the business rules that mean the database or the pool is down, not one row. */
    private static final int SYSTEMIC_FAILURE_LIMIT = 5;

    private final EventRepositoryPort eventRepository;
    private final EventRegistrationRepositoryPort registrationRepository;
    private final EventHoldExpirationService expirationService;

    @Override
    public void execute(Instant now) {
        Instant executionTime = Objects.requireNonNull(now, "Lifecycle execution time cannot be null");
        eventRepository.completeExpiredEvents(executionTime);

        List<EventRegistration> candidates =
                registrationRepository.findExpiredHolds(executionTime, EXPIRATION_BATCH_SIZE);
        int consecutiveFailures = 0;
        for (int index = 0; index < candidates.size(); index++) {
            EventRegistration candidate = candidates.get(index);
            // Each hold expires in its own transaction: one failing row is logged and the rest of the batch still runs.
            try {
                expirationService.expire(candidate, executionTime);
                consecutiveFailures = 0;
            } catch (DomainException rejected) {
                // A broken business rule belongs to this row; the database answered, so it never stops the run.
                consecutiveFailures = 0;
                LOG.warn("Could not expire the hold of registration {} ({}); continuing",
                        candidate.getId(), rejected.getCode());
            } catch (RuntimeException failure) {
                consecutiveFailures++;
                if (consecutiveFailures >= SYSTEMIC_FAILURE_LIMIT) {
                    LOG.error("Stopped expiring holds after {} consecutive failures ({}); {} holds are left for the next run",
                            consecutiveFailures, code(failure), candidates.size() - index - 1);
                    return;
                }
                LOG.warn("Could not expire the hold of registration {} ({}); continuing", candidate.getId(), code(failure));
            }
        }
    }

    private static String code(RuntimeException failure) {
        return failure instanceof DomainException domain ? domain.getCode() : failure.getClass().getSimpleName();
    }

}
