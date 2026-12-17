package com.banking;

import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.repository.AccountRepository;
import com.banking.account.service.AccountService;
import com.banking.security.TokenService;
import com.banking.transaction.repository.TransferLedger;
import com.banking.transfer.dto.TransferRequest;
import com.banking.transfer.service.TransferService;
import com.banking.user.entity.User;
import com.banking.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

abstract class TransferFixture extends MySqlIntegrationTest {
    @Autowired AccountService accounts;
    @Autowired AccountRepository repository;
    @Autowired UserRepository users;
    @Autowired TransferService transfers;
    @Autowired TransferLedger ledger;
    @Autowired TokenService tokens;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;

    record BankAccount(long id, String number) {}

    long owner;
    long other;
    BankAccount source;
    BankAccount destination;
    final UUID key = UUID.randomUUID();

    @BeforeEach
    void setupAccounts() {
        owner = user();
        other = user();
        source = open(owner, "1000");
        destination = open(other, "0");
    }

    private long user() {
        return users.saveAndFlush(new User("Transfer Test", UUID.randomUUID() + "@example.com",
                UUID.randomUUID().toString())).getId();
    }

    BankAccount open(long id, String amount) {
        var account = accounts.create(id, new CreateAccountRequest("Test", amount));
        return new BankAccount(account.id(), account.accountNumber());
    }

    TransferRequest request(BankAccount from, BankAccount to, String amount) {
        return new TransferRequest(from.id(), to.number(), amount, "Example transfer");
    }

    BigDecimal balance(BankAccount account) {
        return jdbc.queryForObject("SELECT balance FROM accounts WHERE id = ?", BigDecimal.class, account.id());
    }

    int count() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM transactions
                WHERE transaction_type = 'TRANSFER' AND initiated_by IN (?, ?)
                """, Integer.class, owner, other);
    }
}
