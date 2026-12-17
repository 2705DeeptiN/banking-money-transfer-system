package com.banking.account.dto;

import java.util.List;

public record AccountListResponse(String totalBalance, String currency, List<AccountResponse> accounts) {}
