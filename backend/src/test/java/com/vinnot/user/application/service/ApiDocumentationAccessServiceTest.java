package com.vinnot.user.application.service;

import com.vinnot.user.application.port.out.LoginAttemptPort;
import com.vinnot.user.application.port.out.PasswordHashingPort;
import com.vinnot.user.application.port.out.UserRepositoryPort;
import com.vinnot.user.domain.model.User;
import com.vinnot.user.domain.valueobject.Email;
import com.vinnot.user.domain.valueobject.LoginLockoutPolicy;
import com.vinnot.user.domain.valueobject.Password;
import com.vinnot.user.domain.valueobject.Role;
import com.vinnot.user.domain.valueobject.SecurityEventType;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApiDocumentationAccessServiceTest {

    private static final String EMAIL = "admin@example.com";
    private static final String PASSWORD = "correct-horse";
    private static final Instant NOW = Instant.parse("2026-11-13T12:00:00Z");
    private static final Instant LOCKED_UNTIL = NOW.plus(LoginLockoutPolicy.DEFAULT_LOCK_DURATION);

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final PasswordHashingPort passwords = mock(PasswordHashingPort.class);
    private final LoginAttemptPort attempts = mock(LoginAttemptPort.class);
    private final LoginLockStarter locks = mock(LoginLockStarter.class);
    private final SecurityEventRecorder events = mock(SecurityEventRecorder.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final LoginAttemptGuard guard = new LoginAttemptGuard(passwords,
            new LoginAttemptRecorder(attempts, LoginLockoutPolicy.defaults(), locks, events, clock), clock);
    private final ApiDocumentationAccessService service = new ApiDocumentationAccessService(users, guard);

    @Test
    void allowsAnActiveVerifiedAdministratorWithTheRightPasswordAndClearsEarlierFailures() {
        User admin = account(user -> user.addRole(Role.ADMIN));

        assertThat(service.allows(EMAIL, PASSWORD)).isTrue();
        assertThat(service.allows("  " + EMAIL + " ", PASSWORD)).isTrue();

        verify(attempts, times(2)).clearFailuresUnlessLocked(admin.getId(), NOW);
        verify(attempts, never()).activeLock(any(), any());
        verify(events, never()).record(any(), any());
    }

    @Test
    void aWrongAdministratorPasswordIsCountedAndRecordedAsAFailedSignIn() {
        User admin = account(user -> user.addRole(Role.ADMIN));
        when(attempts.recordFailure(admin.getId(), NOW)).thenReturn(1);

        assertThat(service.allows(EMAIL, "wrong")).isFalse();

        verify(attempts).recordFailure(admin.getId(), NOW);
        verify(events).record(SecurityEventType.LOGIN_FAILED, admin.getId());
        verify(locks, never()).start(any(), anyInt(), any(), any());
    }

    @Test
    void theFifthWrongPasswordLocksTheAdministratorAndRecordsTheLock() {
        User admin = account(user -> user.addRole(Role.ADMIN));
        when(attempts.recordFailure(admin.getId(), NOW)).thenReturn(LoginLockoutPolicy.DEFAULT_MAX_FAILURES);
        when(locks.start(admin, LoginLockoutPolicy.DEFAULT_MAX_FAILURES, NOW, LOCKED_UNTIL)).thenReturn(true);

        assertThat(service.allows(EMAIL, "wrong")).isFalse();

        verify(events).record(SecurityEventType.LOGIN_FAILED, admin.getId());
        verify(events).record(SecurityEventType.LOGIN_LOCKED, admin.getId());
    }

    @Test
    void aLockedAdministratorIsRefusedEvenWithTheRightPassword() {
        User admin = User.builder().id(UUID.randomUUID()).email(Email.of(EMAIL)).password(Password.fromHash("hash"))
                .username("admin").firstName("Ada").lastName("Admin").emailVerified(true).active(true)
                .roles(Set.of(Role.USER, Role.ADMIN)).failedLoginAttempts(0).loginLockedUntil(LOCKED_UNTIL).build();
        when(users.findByEmail(Email.of(EMAIL))).thenReturn(Optional.of(admin));
        when(passwords.matches(PASSWORD, "hash")).thenReturn(true);

        assertThat(service.allows(EMAIL, PASSWORD)).isFalse();

        verify(passwords, never()).matches(anyString(), eq("hash"));
        verify(attempts, never()).clearFailuresUnlessLocked(any(), any());
    }

    @Test
    void aLockThatStartedAfterTheAccountWasLoadedRefusesTheRightPassword() {
        User admin = account(user -> user.addRole(Role.ADMIN));
        when(attempts.clearFailuresUnlessLocked(admin.getId(), NOW)).thenReturn(Optional.of(LOCKED_UNTIL));

        assertThat(service.allows(EMAIL, PASSWORD)).isFalse();

        verify(attempts, never()).recordFailure(any(), any());
    }

    @Test
    void deniesAccountsThatAreNotActiveVerifiedUnlockedAdministrators() {
        account(user -> { });
        assertThat(service.allows(EMAIL, PASSWORD)).as("not an administrator").isFalse();

        account(user -> user.addRole(Role.MODERATOR));
        assertThat(service.allows(EMAIL, PASSWORD)).as("moderator").isFalse();

        account(user -> { user.addRole(Role.ADMIN); user.lock("SPAM"); });
        assertThat(service.allows(EMAIL, PASSWORD)).as("suspended").isFalse();

        account(user -> { user.addRole(Role.ADMIN); user.deactivate(); });
        assertThat(service.allows(EMAIL, PASSWORD)).as("inactive").isFalse();

        User unverified = User.create("admin", Email.of(EMAIL), Password.fromHash("hash"), "Ada", "Admin");
        unverified.addRole(Role.ADMIN);
        when(users.findByEmail(Email.of(EMAIL))).thenReturn(Optional.of(unverified));
        assertThat(service.allows(EMAIL, PASSWORD)).as("email not verified").isFalse();

        verify(attempts, never()).recordFailure(any(), any());
        verify(events, times(5)).record(SecurityEventType.LOGIN_FAILED, null);
    }

    @Test
    void anAccountThatCannotOpenTheDocsSpendsTheSameHashingTimeAndIsRecorded() {
        when(users.findByEmail(any())).thenReturn(Optional.empty());

        assertThat(service.allows(EMAIL, PASSWORD)).isFalse();
        assertThat(service.allows("other@example.com", PASSWORD)).isFalse();

        verify(passwords, times(2)).matches(PASSWORD, LoginAttemptGuard.DUMMY_PASSWORD_HASH);
        verify(events, times(2)).record(SecurityEventType.LOGIN_FAILED, null);
    }

    @Test
    void deniesMissingAccountsAndMalformedInput() {
        when(users.findByEmail(any())).thenReturn(Optional.empty());

        assertThat(service.allows(EMAIL, PASSWORD)).isFalse();
        assertThat(service.allows("not-an-email", PASSWORD)).isFalse();
        assertThat(service.allows(null, PASSWORD)).isFalse();
        assertThat(service.allows(EMAIL, null)).isFalse();
        assertThat(service.allows(EMAIL, "")).isFalse();
    }

    private User account(Consumer<User> setup) {
        User user = User.create("admin", Email.of(EMAIL), Password.fromHash("hash"), "Ada", "Admin");
        user.verifyEmail();
        setup.accept(user);
        when(users.findByEmail(Email.of(EMAIL))).thenReturn(Optional.of(user));
        when(passwords.matches(PASSWORD, "hash")).thenReturn(true);
        return user;
    }
}
