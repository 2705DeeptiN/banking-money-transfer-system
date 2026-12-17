package com.banking.transaction.repository;

import com.banking.account.entity.Account;
import com.banking.transfer.dto.TransferReceipt;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TransferLedger {
    private final JdbcTemplate jdbc;

    public TransferLedger(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Entry(long sourceId, TransferReceipt receipt) {}

    public Optional<Entry> find(long owner, UUID key) {
        return jdbc.query("""
                SELECT t.source_account_id, t.reference_number, s.account_number AS sender,
                       d.account_number AS recipient, t.amount, s.currency, t.description, t.created_at
                FROM transactions t
                JOIN accounts s ON s.id = t.source_account_id
                JOIN accounts d ON d.id = t.destination_account_id
                WHERE t.initiated_by = ? AND t.idempotency_key = ? AND t.transaction_type = 'TRANSFER'
                """, (rs, row) -> new Entry(rs.getLong("source_account_id"),
                new TransferReceipt(rs.getString("reference_number"), "SUCCESS", rs.getString("sender"),
                        rs.getString("recipient"), rs.getBigDecimal("amount").toPlainString(),
                        rs.getString("currency"), rs.getString("description"),
                        rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC))),
                owner, key.toString()).stream().findFirst();
    }

    public void append(Account source, Account destination, UUID key, BigDecimal amount, String description) {
        jdbc.update("""
                INSERT INTO transactions (reference_number, source_account_id, destination_account_id,
                    initiated_by, transaction_type, amount, description, idempotency_key, created_at)
                VALUES (?, ?, ?, ?, 'TRANSFER', ?, ?, ?, UTC_TIMESTAMP(6))
                """, UUID.randomUUID().toString(), source.getId(), destination.getId(),
                source.getUserId(), amount, description, key.toString());
    }
}
