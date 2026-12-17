package com.banking.transfer.service;

public class TransferException extends RuntimeException {
    public enum Reason {
        ACCOUNT_NOT_FOUND(404, "Account not found."),
        RECIPIENT_NOT_FOUND(404, "Recipient account not found."),
        SELF_TRANSFER(422, "Choose a different destination account."),
        INSUFFICIENT_FUNDS(422, "The account has insufficient funds."),
        BALANCE_LIMIT_EXCEEDED(422, "This transfer would exceed the balance limit."),
        IDEMPOTENCY_CONFLICT(409, "This key was used for a different transfer."),
        TRANSFER_TEMPORARILY_UNAVAILABLE(503, "Please retry with the same idempotency key.");

        public final int status;
        private final String message;

        Reason(int status, String message) {
            this.status = status;
            this.message = message;
        }
    }

    public final Reason reason;

    public TransferException(Reason reason) {
        super(reason.message);
        this.reason = reason;
    }
}
