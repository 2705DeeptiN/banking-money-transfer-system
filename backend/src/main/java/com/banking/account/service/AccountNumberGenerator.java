package com.banking.account.service;

import java.security.SecureRandom;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class AccountNumberGenerator {
    private final SecureRandom random = new SecureRandom();

    public String next() {
        return String.format(Locale.ROOT, "%012d", random.nextLong(1_000_000_000_000L));
    }
}
