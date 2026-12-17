package com.banking.account.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "accounts")
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long userId;

    @Column(length = 12, nullable = false, unique = true, updatable = false, columnDefinition = "char(12)")
    private String accountNumber;

    @Column(length = 60, nullable = false)
    private String accountName;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal balance;

    @Column(nullable = false, updatable = false, columnDefinition = "char(3)")
    private String currency = "INR";

    @CreationTimestamp
    @Column(nullable = false, updatable = false, columnDefinition = "datetime(6)")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false, columnDefinition = "datetime(6)")
    private Instant updatedAt;

    protected Account() {}

    public Account(long userId, String accountNumber, String accountName, BigDecimal balance) {
        this.userId = userId;
        this.accountNumber = accountNumber;
        this.accountName = accountName;
        this.balance = balance.setScale(2);
    }

    public void debit(BigDecimal amount) {
        if (amount.signum() <= 0 || amount.compareTo(balance) > 0) {
            throw new IllegalArgumentException("Invalid debit");
        }
        balance = balance.subtract(amount.setScale(2));
    }

    public void credit(BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Invalid credit");
        }
        balance = balance.add(amount.setScale(2));
    }

    public Long getId() { return id; }
    public long getUserId() { return userId; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountName() { return accountName; }
    public BigDecimal getBalance() { return balance; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
}
