package com.vinnot.shared.infrastructure.persistence;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/**
 * A transaction manager without a resource, for Spring slice tests that only observe where transactions begin: it
 * drives the same synchronization state as a real one ({@code TransactionSynchronizationManager}), so a collaborator
 * can record whether it was called inside an actual, read-only or suspended transaction.
 */
public class SynchronizationOnlyTransactionManager extends AbstractPlatformTransactionManager {
    @Override
    protected Object doGetTransaction() {
        return new Object();
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        // No resource to bind: only the synchronization state matters to these tests.
    }

    @Override
    protected void doCommit(DefaultTransactionStatus status) {
        // Nothing to commit.
    }

    @Override
    protected void doRollback(DefaultTransactionStatus status) {
        // Nothing to roll back.
    }
}
