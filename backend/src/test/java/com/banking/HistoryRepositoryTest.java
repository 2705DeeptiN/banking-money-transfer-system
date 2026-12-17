package com.banking;

import com.banking.transaction.repository.HistoryRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

class HistoryRepositoryTest extends TransferFixture {
    @Autowired HistoryRepository history;

    @Test
    void eachSideHasAnAccountAndTimeIndex() {
        for (String side : new String[] {"source", "destination"}) {
            var columns = jdbc.queryForList("""
                    SELECT column_name FROM information_schema.statistics
                    WHERE table_schema = DATABASE() AND table_name = 'transactions' AND index_name = ?
                    ORDER BY seq_in_index
                    """, String.class, "ix_history_" + side);
            assertThat(columns).containsExactly(side + "_account_id", "created_at", "id");
        }
    }

    @Test
    void timestampTiesAreBrokenByDescendingIdBeforePagination() {
        var internal = open(owner, "0");
        var earlier = transfers.transfer(owner, key, request(source, destination, "2"));
        var later = transfers.transfer(owner, UUID.randomUUID(), request(source, internal, "3"));
        // Set identical timestamps only in this isolated fixture, independent of clock resolution.
        jdbc.update("UPDATE transactions SET created_at = '2020-01-01 00:00:00' WHERE initiated_by = ?", owner);
        var first = history.page(owner, null, PageRequest.of(0, 1));
        var second = history.page(owner, null, PageRequest.of(1, 1));
        assertThat(first.getTotalElements()).isEqualTo(3);
        assertThat(first.getContent().getFirst().referenceNumber()).isEqualTo(later.referenceNumber());
        assertThat(second.getContent().getFirst().referenceNumber()).isEqualTo(earlier.referenceNumber());
        assertThat(history.page(owner, source.id(), PageRequest.of(0, 2)).getContent().getFirst()
                .referenceNumber()).isEqualTo(later.referenceNumber());
        assertThat(history.page(other, source.id(), PageRequest.of(0, 10))).isEmpty();
        assertThat(history.receipt(other, UUID.fromString(later.referenceNumber()))).isEmpty();
    }
}
