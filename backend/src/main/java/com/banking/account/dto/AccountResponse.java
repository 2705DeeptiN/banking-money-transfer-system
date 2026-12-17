package com.banking.account.dto;

import com.banking.account.entity.Account;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record AccountResponse(long id, @Schema(example = "000123456789") String accountNumber,
                              String accountName, @Schema(example = "1250.50") String balance,
                              String currency, Instant createdAt) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getAccountNumber(), account.getAccountName(),
                account.getBalance().toPlainString(), account.getCurrency(), account.getCreatedAt());
    }
}
