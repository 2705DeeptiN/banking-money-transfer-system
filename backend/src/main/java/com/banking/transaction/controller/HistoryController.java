package com.banking.transaction.controller;

import com.banking.transaction.dto.HistoryEntry;
import com.banking.transaction.dto.HistoryPage;
import com.banking.transaction.service.HistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "bearer")
public class HistoryController {
    private final HistoryService history;

    public HistoryController(HistoryService history) {
        this.history = history;
    }

    @GetMapping("/accounts/{accountId}/transactions")
    @Operation(summary = "Read one owned account's history",
            description = "Newest first. Debits leave this account and credits enter it. Page numbers start at zero.")
    public HistoryPage account(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long accountId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return history.account(Long.parseLong(jwt.getSubject()), accountId, page, size);
    }

    @GetMapping("/transactions")
    @Operation(summary = "List your activity across all accounts",
            description = "Newest first. Each internal transfer appears once. Page numbers start at zero.")
    public HistoryPage combined(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return history.combined(Long.parseLong(jwt.getSubject()), page, size);
    }

    @GetMapping("/transactions/{referenceNumber}")
    @Operation(summary = "Get a transaction receipt",
            description = "Either participant may read a transfer. An inaccessible or unknown reference returns 404.")
    public HistoryEntry receipt(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID referenceNumber) {
        return history.receipt(Long.parseLong(jwt.getSubject()), referenceNumber);
    }
}
