package com.banking.transaction.dto;

import java.util.List;
import org.springframework.data.domain.Page;

public record HistoryPage(List<HistoryEntry> content, int page, int size, long totalElements, int totalPages) {
    public static HistoryPage from(Page<HistoryEntry> result) {
        return new HistoryPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
