package com.banking.transaction.dto;

import java.time.Instant;

public record HistoryEntry(String referenceNumber, String type, Direction direction,
                           String amount, String currency, String sourceAccountNumber,
                           String destinationAccountNumber, String description, Instant createdAt) {
    public enum Direction { DEBIT, CREDIT, INTERNAL }
}
