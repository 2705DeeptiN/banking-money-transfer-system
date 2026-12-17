package com.banking.transfer.dto;

import java.time.Instant;

public record TransferReceipt(String referenceNumber, String status, String sourceAccountNumber,
                              String destinationAccountNumber, String amount, String currency,
                              String description, Instant createdAt) {}
