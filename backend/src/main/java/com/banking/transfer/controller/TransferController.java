package com.banking.transfer.controller;

import com.banking.transfer.dto.TransferReceipt;
import com.banking.transfer.dto.TransferRequest;
import com.banking.transfer.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transfers")
@SecurityRequirement(name = "bearer")
public class TransferController {
    private final TransferService transfers;

    public TransferController(TransferService transfers) {
        this.transfers = transfers;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Transfer INR from an owned account",
            description = "Reuse the UUID and identical details for retries. A changed request returns 409. "
                    + "Invalid funds, self-transfers and balance overflow return 422. Retry lock failures (503) with the same key.")
    public TransferReceipt transfer(@AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Unique UUID per user and intended transfer")
            @RequestHeader("Idempotency-Key")
            @Pattern(regexp = "(?i)[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}") String key,
            @Valid @RequestBody TransferRequest request) {
        return transfers.transfer(Long.parseLong(jwt.getSubject()), UUID.fromString(key), request);
    }
}
