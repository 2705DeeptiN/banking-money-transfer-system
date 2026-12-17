package com.banking.transaction.entity;

import com.banking.account.entity.Account;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "transactions")
public class OpeningBalance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "char(36)")
    private String referenceNumber;

    @Column(nullable = false)
    private long destinationAccountId;

    @Column(nullable = false)
    private long initiatedBy;

    @Column(nullable = false, length = 20)
    private String transactionType;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    @CreationTimestamp
    @Column(nullable = false, columnDefinition = "datetime(6)")
    private Instant createdAt;

    protected OpeningBalance() {}

    public OpeningBalance(Account account) {
        referenceNumber = UUID.randomUUID().toString();
        transactionType = "OPENING_BALANCE";
        destinationAccountId = account.getId();
        initiatedBy = account.getUserId();
        amount = account.getBalance();
    }
}
