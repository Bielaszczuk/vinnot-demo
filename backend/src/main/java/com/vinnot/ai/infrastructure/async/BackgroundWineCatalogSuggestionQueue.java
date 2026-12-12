package com.vinnot.ai.infrastructure.async;

import com.vinnot.ai.application.port.out.WineCatalogSuggestionQueue;
import com.vinnot.wine.application.command.model.SuggestMissingWineCatalogDataCommand;
import com.vinnot.wine.application.port.in.SuggestMissingWineCatalogDataUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Runs the missing-catalog-data lookup of a wine on its own thread after the profile is saved (#563), like the
 * background social copy queue, one lookup at a time. The profile response never waits on it. Its provider call
 * takes the admission's dedicated lowest-priority lane ({@code AiProviderAdmissionPort#acquireLowPriority}), outside
 * the background and interactive slots, so it never makes a profile, comparison or scan fail for capacity; when that
 * lane is busy the lookup is skipped. A wine already waiting is not queued twice. Every failure is logged and
 * swallowed; nothing is durable, so a lost or skipped lookup runs again the next time that wine's profile is generated.
 */
@Component
public class BackgroundWineCatalogSuggestionQueue implements WineCatalogSuggestionQueue, DisposableBean {

    private static final Logger LOGGER = LoggerFactory.getLogger(BackgroundWineCatalogSuggestionQueue.class);
    private static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(10);

    private final SuggestMissingWineCatalogDataUseCase suggestMissingData;
    private final ExecutorService runner;
    private final Set<UUID> waiting = ConcurrentHashMap.newKeySet();

    @Autowired
    public BackgroundWineCatalogSuggestionQueue(SuggestMissingWineCatalogDataUseCase suggestMissingData) {
        this(suggestMissingData,
                Executors.newSingleThreadExecutor(Thread.ofVirtual().name("catalog-suggestion-", 0).factory()));
    }

    BackgroundWineCatalogSuggestionQueue(SuggestMissingWineCatalogDataUseCase suggestMissingData,
                                         ExecutorService runner) {
        this.suggestMissingData = suggestMissingData;
        this.runner = runner;
    }

    @Override
    public void enqueue(UUID wineId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    submit(wineId);
                }
            });
        } else {
            submit(wineId);
        }
    }

    private void submit(UUID wineId) {
        if (!waiting.add(wineId)) {
            return;
        }
        try {
            runner.execute(() -> run(wineId));
        } catch (RejectedExecutionException exception) {
            waiting.remove(wineId);
            LOGGER.warn("Catalog suggestion lookup for wine {} was not queued: {}", wineId, exception.getMessage());
        }
    }

    private void run(UUID wineId) {
        waiting.remove(wineId);
        try {
            int stored = suggestMissingData.execute(new SuggestMissingWineCatalogDataCommand(wineId));
            if (stored > 0) {
                LOGGER.info("Stored {} catalog suggestion(s) for wine {} awaiting review", stored, wineId);
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("Catalog suggestion lookup for wine {} failed: {}", wineId, exception.getMessage());
        }
    }

    @Override
    public void destroy() throws InterruptedException {
        runner.shutdown();
        if (!runner.awaitTermination(SHUTDOWN_WAIT.toSeconds(), TimeUnit.SECONDS)) {
            LOGGER.info("Catalog suggestion lookups were still running at shutdown; they run again on the next profile");
            runner.shutdownNow();
        }
    }
}
