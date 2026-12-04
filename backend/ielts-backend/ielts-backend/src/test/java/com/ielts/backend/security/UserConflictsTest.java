package com.ielts.backend.security;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserConflictsTest {

    @Test
    void mapsEachUniqueConstraintToItsOwnCode() {
        assertThat(UserConflicts.from(violation(UserConflicts.USERNAME_CONSTRAINT)).getCode()).isEqualTo("USERNAME_TAKEN");
        assertThat(UserConflicts.from(violation(UserConflicts.EMAIL_CONSTRAINT)).getCode()).isEqualTo("EMAIL_TAKEN");
    }

    @Test
    void rethrowsOtherViolations() {
        DataIntegrityViolationException other = violation("chk_users_username_lower");
        assertThatThrownBy(() -> UserConflicts.from(other)).isSameAs(other);
    }

    @Test
    void jwtServiceRefusesToStartWithoutSecretUnlessAllowed() {
        assertThatThrownBy(() -> new JwtTokenService("", Duration.ofHours(1), false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
        assertThat(new JwtTokenService("", Duration.ofHours(1), true).decoder()).isNotNull();
    }

    private static DataIntegrityViolationException violation(String constraint) {
        var cause = new ConstraintViolationException("duplicate", new SQLException("duplicate", "23505"), constraint);
        return new DataIntegrityViolationException("could not execute statement", cause);
    }
}
