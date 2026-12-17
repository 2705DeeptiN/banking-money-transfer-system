package com.banking.account.controller;

import com.banking.account.dto.AccountListResponse;
import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts")
@SecurityRequirement(name = "bearer")
public class AccountController {
    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Open an INR account", description = "Send a non-negative decimal string. Positive funding creates one opening record.")
    public AccountResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateAccountRequest request) {
        return accounts.create(Long.parseLong(jwt.getSubject()), request);
    }

    @GetMapping
    @Operation(summary = "List your accounts with the combined INR balance")
    public AccountListResponse list(@AuthenticationPrincipal Jwt jwt) {
        return accounts.list(Long.parseLong(jwt.getSubject()));
    }

    @GetMapping("/{accountId}")
    @Operation(summary = "Get your account by ID", description = "Missing and inaccessible accounts both return 404.")
    public AccountResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long accountId) {
        return accounts.get(Long.parseLong(jwt.getSubject()), accountId);
    }
}
