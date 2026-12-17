package com.banking.transaction.service;

import com.banking.account.repository.AccountRepository;
import com.banking.account.service.AccountException;
import com.banking.transaction.dto.HistoryEntry;
import com.banking.transaction.dto.HistoryPage;
import com.banking.transaction.repository.HistoryRepository;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class HistoryService {
    private final HistoryRepository history;
    private final AccountRepository accounts;

    public HistoryService(HistoryRepository history, AccountRepository accounts) {
        this.history = history;
        this.accounts = accounts;
    }

    public HistoryPage account(long owner, long accountId, int page, int size) {
        // Distinguish an empty owned account from a missing or inaccessible account.
        if (!accounts.existsByIdAndUserId(accountId, owner)) {
            throw new AccountException(AccountException.Reason.ACCOUNT_NOT_FOUND);
        }
        return HistoryPage.from(history.page(owner, accountId, PageRequest.of(page, size)));
    }

    public HistoryPage combined(long owner, int page, int size) {
        return HistoryPage.from(history.page(owner, null, PageRequest.of(page, size)));
    }

    public HistoryEntry receipt(long owner, UUID reference) {
        return history.receipt(owner, reference).orElseThrow(TransactionNotFoundException::new);
    }
}
