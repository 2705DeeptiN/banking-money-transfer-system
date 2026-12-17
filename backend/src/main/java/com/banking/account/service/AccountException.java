package com.banking.account.service;

public class AccountException extends RuntimeException {
    public enum Reason {
        ACCOUNT_NOT_FOUND(404, "Account not found."),
        ACCOUNT_NUMBER_UNAVAILABLE(503, "Unable to allocate an account number. Try again.");

        public final int status;
        private final String message;

        Reason(int status, String message) {
            this.status = status;
            this.message = message;
        }
    }

    public final Reason reason;

    public AccountException(Reason reason) {
        super(reason.message);
        this.reason = reason;
    }
}
