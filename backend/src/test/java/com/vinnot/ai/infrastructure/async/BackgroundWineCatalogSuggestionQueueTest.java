package com.vinnot.ai.infrastructure.async;

import com.vinnot.wine.application.command.model.SuggestMissingWineCatalogDataCommand;
import com.vinnot.wine.application.port.in.SuggestMissingWineCatalogDataUseCase;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BackgroundWineCatalogSuggestionQueueTest {

    private final SuggestMissingWineCatalogDataUseCase useCase = mock(SuggestMissingWineCatalogDataUseCase.class);
    private final ManualExecutor executor = new ManualExecutor();
    private final BackgroundWineCatalogSuggestionQueue queue = new BackgroundWineCatalogSuggestionQueue(useCase, executor);

    @Test
    void returnsAtOnceAndRunsTheLookupOnItsOwnThread() {
        UUID wine = UUID.randomUUID();

        queue.enqueue(wine);

        verifyNoInteractions(useCase);
        executor.runAll();
        verify(useCase).execute(new SuggestMissingWineCatalogDataCommand(wine));
    }

    @Test
    void queuesAWaitingWineOnceAndAgainAfterItRan() {
        UUID wine = UUID.randomUUID();

        queue.enqueue(wine);
        queue.enqueue(wine);
        executor.runAll();
        queue.enqueue(wine);
        executor.runAll();

        verify(useCase, times(2)).execute(new SuggestMissingWineCatalogDataCommand(wine));
    }

    @Test
    void swallowsAFailingLookupAndARejectedSubmission() {
        when(useCase.execute(any())).thenThrow(new IllegalStateException("provider down"));
        queue.enqueue(UUID.randomUUID());

        assertThatCode(executor::runAll).doesNotThrowAnyException();

        executor.shutdown();
        assertThatCode(() -> queue.enqueue(UUID.randomUUID())).doesNotThrowAnyException();
    }

    /** Runs submitted tasks only when the test asks, so the caller's return is observable before the lookup. */
    private static final class ManualExecutor extends AbstractExecutorService {
        private final List<Runnable> tasks = new ArrayList<>();
        private boolean shutdown;

        void runAll() {
            List<Runnable> pending = new ArrayList<>(tasks);
            tasks.clear();
            pending.forEach(Runnable::run);
        }

        @Override
        public void execute(Runnable command) {
            if (shutdown) {
                throw new RejectedExecutionException("shut down");
            }
            tasks.add(command);
        }

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            return List.copyOf(tasks);
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown && tasks.isEmpty();
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }
    }
}
