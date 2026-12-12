package com.vinnot.user.application.query.handler;

import com.vinnot.shared.infrastructure.persistence.SynchronizationOnlyTransactionManager;
import com.vinnot.shared.infrastructure.storage.PublicAvatarUrlResolver;
import com.vinnot.user.application.port.in.GetPublicUserProfileUseCase;
import com.vinnot.user.application.port.out.SocialProfilePort;
import com.vinnot.user.application.port.out.SocialProfilePort.SocialProfile;
import com.vinnot.user.application.port.out.UserRepositoryPort;
import com.vinnot.user.application.query.model.GetPublicUserProfileQuery;
import com.vinnot.user.domain.model.User;
import com.vinnot.user.domain.valueobject.Email;
import com.vinnot.user.domain.valueobject.Password;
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
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * #556 re-audit: the social part of a public profile refreshes taste affinities in a write transaction of its own, so
 * {@link GetPublicUserProfileQueryHandler} asks for it with no transaction active and never holds a pooled connection
 * while the refresh waits for another.
 */
@SpringJUnitConfig(GetPublicUserProfileQueryHandlerTransactionTest.Config.class)
class GetPublicUserProfileQueryHandlerTransactionTest {
    @Autowired
    private GetPublicUserProfileUseCase profiles;
    @Autowired
    private UserRepositoryPort users;
    @Autowired
    private SocialProfilePort social;

    @Test
    void theSocialProfileIsReadOutsideAnyTransaction() {
        User user = User.create("ana", Email.of("ana@vinnot.com"), Password.fromHash("hash"), "Ana", "Pérez");
        UUID viewer = UUID.randomUUID();
        List<Boolean> transactionActive = new ArrayList<>();
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(social.profile(viewer, user.getId())).thenAnswer(invocation -> {
            transactionActive.add(TransactionSynchronizationManager.isActualTransactionActive());
            return new SocialProfile("LAGAR", 3, 2, 5, 7L, true, true, false, 80, null, null);
        });

        var profile = profiles.execute(new GetPublicUserProfileQuery(viewer, user.getId()));

        assertThat(transactionActive).containsExactly(false);
        assertThat(profile.username()).isEqualTo("ana");
        assertThat(profile.affinityPercent()).isEqualTo(80);
    }

    @Configuration
    @EnableTransactionManagement
    static class Config {
        @Bean
        PlatformTransactionManager transactionManager() {
            return new SynchronizationOnlyTransactionManager();
        }

        @Bean
        UserRepositoryPort users() {
            return mock(UserRepositoryPort.class);
        }

        @Bean
        SocialProfilePort social() {
            return mock(SocialProfilePort.class);
        }

        @Bean
        GetPublicUserProfileQueryHandler profiles(UserRepositoryPort users, SocialProfilePort social) {
            return new GetPublicUserProfileQueryHandler(users, social,
                    new PublicAvatarUrlResolver("https://api.vinnot.test/api"));
        }
    }
}
