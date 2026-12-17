package com.banking.transaction.repository;

import com.banking.transaction.dto.HistoryEntry;
import com.banking.transaction.dto.HistoryEntry.Direction;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class HistoryRepository {
    // UNION removes the second match when both accounts belong to this user.
    // Page just the indexed identifiers before joining the full receipt fields.
    private static final String VISIBLE = """
            WITH visible AS (
                SELECT t.id, t.created_at
                FROM accounts a JOIN transactions t ON t.source_account_id = a.id
                WHERE a.user_id = :owner AND (:account IS NULL OR a.id = :account)
                UNION
                SELECT t.id, t.created_at
                FROM accounts a JOIN transactions t ON t.destination_account_id = a.id
                WHERE a.user_id = :owner AND (:account IS NULL OR a.id = :account)
            )
            """;

    private static final String PROJECTION = """
            SELECT t.reference_number, t.transaction_type, t.amount, t.description, t.created_at,
                   s.account_number AS sender, d.account_number AS recipient, d.currency,
                   CASE
                       WHEN :account IS NOT NULL THEN
                           CASE WHEN s.id = :account THEN 'DEBIT' ELSE 'CREDIT' END
                       WHEN s.user_id = :owner AND d.user_id = :owner THEN 'INTERNAL'
                       WHEN s.user_id = :owner THEN 'DEBIT'
                       ELSE 'CREDIT'
                   END AS direction
            FROM transactions t
            LEFT JOIN accounts s ON s.id = t.source_account_id
            JOIN accounts d ON d.id = t.destination_account_id
            """;

    private static final RowMapper<HistoryEntry> ENTRY = (rs, row) -> new HistoryEntry(
            rs.getString("reference_number"), rs.getString("transaction_type"),
            Direction.valueOf(rs.getString("direction")), rs.getBigDecimal("amount").toPlainString(),
            rs.getString("currency"), rs.getString("sender"), rs.getString("recipient"),
            rs.getString("description"), rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC));

    private final NamedParameterJdbcTemplate jdbc;

    public HistoryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Page<HistoryEntry> page(long owner, Long account, Pageable page) {
        var params = scope(owner, account)
                .addValue("limit", page.getPageSize()).addValue("offset", page.getOffset());
        var entries = jdbc.query(VISIBLE + PROJECTION + """
                JOIN (SELECT id FROM visible ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset)
                    AS selected ON selected.id = t.id
                ORDER BY t.created_at DESC, t.id DESC
                """, params, ENTRY);
        return PageableExecutionUtils.getPage(entries, page,
                () -> jdbc.queryForObject(VISIBLE + "SELECT COUNT(*) FROM visible", params, Long.class));
    }

    public Optional<HistoryEntry> receipt(long owner, UUID reference) {
        var params = scope(owner, null).addValue("reference", reference.toString());
        return jdbc.query(PROJECTION + """
                WHERE t.reference_number = :reference AND (s.user_id = :owner OR d.user_id = :owner)
                """, params, ENTRY).stream().findFirst();
    }

    private MapSqlParameterSource scope(long owner, Long account) {
        return new MapSqlParameterSource("owner", owner).addValue("account", account, java.sql.Types.BIGINT);
    }
}
