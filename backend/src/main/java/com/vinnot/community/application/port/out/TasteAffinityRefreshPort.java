package com.vinnot.community.application.port.out;

import java.util.UUID;

/**
 * Brings a member's taste affinities up to date with their ratings before a read that depends on them (#556), so the
 * wheel, the quiz prompt and the suggestions do not wait for the nightly recompute.
 */
public interface TasteAffinityRefreshPort {
    /**
     * Recomputes the member's affinities when they no longer match the member's ratings; otherwise changes nothing.
     * It never fails the read: when it cannot refresh, the stored affinities stay until the nightly recompute. It writes
     * in a transaction of its own, so callers invoke it outside any transaction: inside one, the read would hold a
     * pooled connection while the refresh waits for a second.
     */
    void refreshIfStale(UUID userId);
}
