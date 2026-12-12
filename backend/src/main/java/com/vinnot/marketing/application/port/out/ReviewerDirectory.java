package com.vinnot.marketing.application.port.out;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * The email and username of each account that reviewed or edited a social post, so the admin sees who did it (#489,
 * #556).
 */
public interface ReviewerDirectory {
    /** The reviewers by account id; ids without an account are left out. */
    Map<UUID, Reviewer> reviewersOf(Collection<UUID> accountIds);

    /** An account's email and username. */
    record Reviewer(String email, String username) { }
}
