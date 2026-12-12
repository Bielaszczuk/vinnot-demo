package com.vinnot.user.application.service;

import com.vinnot.shared.application.port.ApiDocumentationAccessPort;
import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.user.application.port.out.UserRepositoryPort;
import com.vinnot.user.domain.exception.LoginTemporarilyLockedException;
import com.vinnot.user.domain.model.User;
import com.vinnot.user.domain.valueobject.Email;
import com.vinnot.user.domain.valueobject.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Optional;

/**
 * Lets only active, verified, unlocked administrators open Swagger with their
 * Vinnot email and password (#431). The password goes through the sign-in
 * lockout (#482): wrong passwords count toward the same temporary lock and are
 * recorded as {@code LOGIN_FAILED}/{@code LOGIN_LOCKED}, and a locked account is
 * refused whatever the password. It runs outside any transaction, as the
 * lockout requires.
 */
@Service
@RequiredArgsConstructor
public class ApiDocumentationAccessService implements ApiDocumentationAccessPort {

    private final UserRepositoryPort users;
    private final LoginAttemptGuard passwordChecks;

    @Override
    public boolean allows(String email, String password) {
        if (Objects.isNull(email) || Objects.isNull(password) || password.isEmpty()) {
            return false;
        }
        Optional<User> administrator = findByEmail(email)
                .filter(User::isActive)
                .filter(user -> !user.isLocked())
                .filter(User::isEmailVerified)
                .filter(user -> user.hasRole(Role.ADMIN))
                .filter(user -> Objects.nonNull(user.getPassword()));
        if (administrator.isEmpty()) {
            // Spends the same hashing time, so response times do not reveal which emails are administrators.
            passwordChecks.rejectUnknownAccount(password);
            return false;
        }
        try {
            return passwordChecks.passwordMatches(administrator.get(), password);
        } catch (LoginTemporarilyLockedException locked) {
            return false;
        }
    }

    private Optional<User> findByEmail(String email) {
        try {
            return users.findByEmail(Email.of(email.trim()));
        } catch (DomainException invalidEmail) {
            return Optional.empty();
        }
    }
}
