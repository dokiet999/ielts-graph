package com.ielts.backend.security;

import com.ielts.backend.exception.customException.ConflictException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Turns a unique violation on {@code users} into the right 409 code. Used when two requests create
 * the same username or email at the same moment, after the existsBy... checks have both passed.
 * The database cannot be queried again at that point: PostgreSQL has aborted the transaction.
 */
public final class UserConflicts {

    /** Named in V3__add_username_to_users.sql. */
    static final String USERNAME_CONSTRAINT = "uq_users_username";
    /** Default name PostgreSQL gave the UNIQUE of V1__init_schema.sql. */
    static final String EMAIL_CONSTRAINT = "users_email_key";

    private UserConflicts() {
    }

    /** Returns the 409 to throw, or rethrows the original exception when it is not a known conflict. */
    public static ConflictException from(DataIntegrityViolationException ex) {
        String constraint = constraintName(ex);
        if (USERNAME_CONSTRAINT.equalsIgnoreCase(constraint)) {
            return new ConflictException("USERNAME_TAKEN", "Username already exists");
        }
        if (EMAIL_CONSTRAINT.equalsIgnoreCase(constraint)) {
            return new ConflictException("EMAIL_TAKEN", "Email already exists");
        }
        throw ex;
    }

    private static String constraintName(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation) {
                return violation.getConstraintName();
            }
        }
        return null;
    }
}
