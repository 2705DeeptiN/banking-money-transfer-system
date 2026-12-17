package com.banking.account.service;

import com.banking.account.dto.AccountListResponse;
import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.entity.Account;
import com.banking.account.repository.AccountRepository;
import com.banking.transaction.entity.OpeningBalance;
import com.banking.transaction.repository.OpeningBalanceWriter;
import java.math.BigDecimal;
import java.sql.SQLException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static com.banking.account.service.AccountException.Reason.*;

@Service
public class AccountService {
    private static final int MAX_ATTEMPTS = 5;
    private final AccountRepository accounts;
    private final AccountNumberGenerator numbers;
    private final OpeningBalanceWriter openings;
    private final TransactionTemplate transaction;

    public AccountService(AccountRepository accounts, AccountNumberGenerator numbers,
                          OpeningBalanceWriter openings, TransactionTemplate transaction) {
        this.accounts = accounts;
        this.numbers = numbers;
        this.openings = openings;
        this.transaction = transaction;
    }

    public AccountResponse create(long owner, CreateAccountRequest request) {
        BigDecimal amount = new BigDecimal(request.initialBalance()).setScale(2);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            var account = new Account(owner, numbers.next(), request.accountName(), amount);
            try {
                // Retry outside the failed transaction so each attempt has a clean persistence context.
                return transaction.execute(status -> {
                    accounts.saveAndFlush(account);
                    if (amount.signum() > 0) {
                        openings.append(new OpeningBalance(account));
                    }
                    return AccountResponse.from(account);
                });
            } catch (DataIntegrityViolationException error) {
                if (!(error.getMostSpecificCause() instanceof SQLException sql)
                        || sql.getErrorCode() != 1062 || !sql.getMessage().contains("uk_accounts_number")) {
                    throw error;
                }
            }
        }
        throw new AccountException(ACCOUNT_NUMBER_UNAVAILABLE);
    }

    @Transactional(readOnly = true)
    public AccountListResponse list(long owner) {
        var owned = accounts.findAllByUserIdOrderByIdAsc(owner);
        var total = owned.stream().map(Account::getBalance).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new AccountListResponse(total.toPlainString(), "INR",
                owned.stream().map(AccountResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public AccountResponse get(long owner, long id) {
        return accounts.findByIdAndUserId(id, owner).map(AccountResponse::from)
                .orElseThrow(() -> new AccountException(ACCOUNT_NOT_FOUND));
    }
}
