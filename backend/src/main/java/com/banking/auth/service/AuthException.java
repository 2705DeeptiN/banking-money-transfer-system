package com.banking.auth.service;

public class AuthException extends RuntimeException {
    public enum Reason {
        EMAIL_ALREADY_EXISTS(409, "Email is already registered."),
        INVALID_CREDENTIALS(401, "Invalid email or password."),
        UNAUTHORIZED(401, "Authentication required.");

        public final int status;
        private final String message;

        Reason(int status, String message) {
            this.status = status;
            this.message = message;
        }
    }

    public final Reason reason;

    public AuthException(Reason reason) {
        super(reason.message);
        this.reason = reason;
    }
}
