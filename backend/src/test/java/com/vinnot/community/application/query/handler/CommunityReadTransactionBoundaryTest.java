package com.vinnot.community.application.query.handler;

import com.vinnot.community.application.port.in.GetSocialUseCase;
import com.vinnot.community.application.port.in.GetTasteQuizUseCase;
import com.vinnot.community.application.port.out.CommunityProfileAccessPort;
import com.vinnot.community.application.port.out.MemberBadgePort;
import com.vinnot.community.application.port.out.SensoryFamilyPort;
import com.vinnot.community.application.port.out.SocialQueryPort;
import com.vinnot.community.application.port.out.SocialQueryPort.MemberFacts;
import com.vinnot.community.application.port.out.TasteAdjustmentRepositoryPort;
import com.vinnot.community.application.port.out.TasteAffinityRefreshPort;
import com.vinnot.community.application.port.out.TasteQuizRepositoryPort;
import com.vinnot.community.domain.model.CellarVisibility;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import com.vinnot.shared.infrastructure.persistence.SynchronizationOnlyTransactionManager;
import com.vinnot.shared.infrastructure.storage.PublicAvatarUrlResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * #556 re-audit: the affinity refresh opens its own write transaction, so the reads that ask for it
 * ({@link GetSocialQueryHandler} suggestions and profile, {@link GetTasteQuizQueryHandler}) call it with no transaction
 * of their own active; a read then holds at most one pooled connection at a time. The other social reads keep their
 * read-only transaction.
 */
@SpringJUnitConfig(CommunityReadTransactionBoundaryTest.Config.class)
class CommunityReadTransactionBoundaryTest {
    private final UUID viewer = UUID.randomUUID();
    private final UUID member = UUID.randomUUID();
    private final List<Boolean> transactionActiveAtRefresh = new ArrayList<>();

    @Autowired
    private GetSocialUseCase socialReads;
    @Autowired
    private GetTasteQuizUseCase quizReads;
    @Autowired
    private SocialQueryPort social;
    @Autowired
    private TasteQuizRepositoryPort quizzes;
    @Autowired
    private TasteAdjustmentRepositoryPort adjustments;
    @Autowired
    private TasteAffinityRefreshPort affinities;

    @BeforeEach
    void recordTheTransactionStateAtEachRefresh() {
        reset(social, quizzes, adjustments, affinities);
        doAnswer(invocation -> transactionActiveAtRefresh.add(
                TransactionSynchronizationManager.isActualTransactionActive()))
                .when(affinities).refreshIfStale(any());
        when(social.tastes(anyCollection())).thenReturn(Map.of());
        when(quizzes.find(any())).thenReturn(Optional.empty());
        when(adjustments.find(any())).thenReturn(Map.of());
    }

    @Test
    void suggestionsRefreshTheViewerOutsideAnyTransaction() {
        socialReads.suggestions(viewer, 5);
        assertThat(transactionActiveAtRefresh).containsExactly(false);
    }

    @Test
    void anotherMembersProfileRefreshesBothMembersOutsideAnyTransaction() {
        when(social.memberFacts(member, viewer)).thenReturn(Optional.of(
                new MemberFacts(CellarVisibility.PUBLIC, false, false, 0, 0, 0, 0)));
        socialReads.profile(viewer, member);
        assertThat(transactionActiveAtRefresh).containsExactly(false, false);
    }

    @Test
    void thePendingQuizRefreshesTheMemberOutsideAnyTransaction() {
        quizReads.execute(member);
        assertThat(transactionActiveAtRefresh).containsExactly(false);
    }

    @Test
    void readsWithoutARefreshKeepTheirReadOnlyTransaction() {
        List<Boolean> readOnlyTransaction = new ArrayList<>();
        when(social.isActiveMember(member)).thenAnswer(invocation -> {
            readOnlyTransaction.add(TransactionSynchronizationManager.isActualTransactionActive()
                    && TransactionSynchronizationManager.isCurrentTransactionReadOnly());
            return false;
        });
        assertThatThrownBy(() -> socialReads.followers(null, member, 0, 10))
                .isInstanceOf(EntityNotFoundException.class);
        assertThat(readOnlyTransaction).containsExactly(true);
    }

    @Configuration
    @EnableTransactionManagement
    static class Config {
        @Bean
        PlatformTransactionManager transactionManager() {
            return new SynchronizationOnlyTransactionManager();
        }

        @Bean
        SocialQueryPort social() {
            return mock(SocialQueryPort.class);
        }

        @Bean
        TasteQuizRepositoryPort quizzes() {
            return mock(TasteQuizRepositoryPort.class);
        }

        @Bean
        TasteAdjustmentRepositoryPort adjustments() {
            return mock(TasteAdjustmentRepositoryPort.class);
        }

        @Bean
        TasteAffinityRefreshPort affinities() {
            return mock(TasteAffinityRefreshPort.class);
        }

        @Bean
        GetSocialQueryHandler socialReads(SocialQueryPort social, TasteQuizRepositoryPort quizzes,
                TasteAdjustmentRepositoryPort adjustments, TasteAffinityRefreshPort affinities) {
            return new GetSocialQueryHandler(social, mock(CommunityProfileAccessPort.class), mock(MemberBadgePort.class),
                    mock(SensoryFamilyPort.class), quizzes, adjustments,
                    new PublicAvatarUrlResolver("https://api.vinnot.test/api"), affinities);
        }

        @Bean
        GetTasteQuizQueryHandler quizReads(TasteQuizRepositoryPort quizzes, SocialQueryPort social,
                TasteAffinityRefreshPort affinities) {
            return new GetTasteQuizQueryHandler(quizzes, social, affinities);
        }
    }
}
