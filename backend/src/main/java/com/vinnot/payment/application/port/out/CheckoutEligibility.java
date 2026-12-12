package com.vinnot.payment.application.port.out;

import com.vinnot.payment.domain.model.CheckoutSnapshot;
import java.time.Instant;

/** Rechecks current reservation/account state; does not grant payment approval. */
public interface CheckoutEligibility {
    /** A checkout can still be started or handed out now: the hold must still be active. */
    void verify(CheckoutSnapshot snapshot);

    /**
     * A provider payment approved at {@code approvedAt} may still be credited: time rules are judged at the approval,
     * so a payment approved before the hold ended stays eligible when it is processed later. A hold the expiry job
     * already released is eligible only while its spots are still free and the buyer holds no newer active registration.
     */
    void verifyApproval(CheckoutSnapshot snapshot, Instant approvedAt);
}
