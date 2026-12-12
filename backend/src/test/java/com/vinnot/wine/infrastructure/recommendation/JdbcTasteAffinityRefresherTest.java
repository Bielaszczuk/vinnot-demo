package com.vinnot.wine.infrastructure.recommendation;

import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.time.Clock;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** #556: a refresh that cannot run leaves the stored affinities and never fails the read that asked for it. */
class JdbcTasteAffinityRefresherTest {
    @Test
    void aDatabaseFailureRollsTheRefreshBackWithoutFailingTheRead() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        TransactionStatus status = mock(TransactionStatus.class);
        when(transactions.getTransaction(any())).thenReturn(status);
        when(jdbc.queryForObject(anyString(), any(Class.class), any(Object[].class)))
                .thenThrow(new QueryTimeoutException("statement timeout"));

        assertThatCode(() -> new JdbcTasteAffinityRefresher(jdbc, transactions, Clock.systemUTC())
                .refreshIfStale(UUID.randomUUID())).doesNotThrowAnyException();
        verify(transactions).rollback(status);
    }

    @Test
    void aTransactionThatCannotStartNeverFailsTheRead() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any()))
                .thenThrow(new CannotCreateTransactionException("connection pool timeout"));

        assertThatCode(() -> new JdbcTasteAffinityRefresher(jdbc, transactions, Clock.systemUTC())
                .refreshIfStale(UUID.randomUUID())).doesNotThrowAnyException();
        verifyNoInteractions(jdbc);
    }
}
