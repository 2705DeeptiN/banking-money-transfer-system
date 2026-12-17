package com.banking.transfer.service;

import com.banking.account.entity.Account;
import com.banking.account.repository.AccountRepository;
import com.banking.transaction.repository.TransferLedger;
import com.banking.transfer.dto.TransferReceipt;
import com.banking.transfer.dto.TransferRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static com.banking.transfer.service.TransferException.Reason.*;

@Service
public class TransferService {
    private static final BigDecimal MAX_BALANCE = new BigDecimal("99999999999999999.99");
    private final AccountRepository accounts;
    private final TransferLedger ledger;
    private final TransactionTemplate transaction;

    public TransferService(AccountRepository accounts, TransferLedger ledger, PlatformTransactionManager manager) {
        this.accounts = accounts;
        this.ledger = ledger;
        transaction = new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    public TransferReceipt transfer(long owner, UUID key, TransferRequest request) {
        try {
            return transaction.execute(status -> execute(owner, key, request));
        } catch (DuplicateKeyException duplicate) {
            // Disjoint pairs can race on the unique user/key index. Both balance updates
            // have already rolled back here. Never read the winner in the failed transaction.
            return transaction.execute(status -> ledger.find(owner, key)
                    .map(entry -> replay(entry, request)).orElseThrow(() -> duplicate));
        } catch (RuntimeException error) {
            if (lockFailure(error)) {
                throw new TransferException(TRANSFER_TEMPORARILY_UNAVAILABLE);
            }
            throw error;
        }
    }

    private TransferReceipt execute(long owner, UUID key, TransferRequest request) {
        var existing = ledger.find(owner, key);
        if (existing.isPresent()) {
            return replay(existing.get(), request);
        }

        // Scalar lookups avoid caching unlocked balances in the JPA persistence context.
        long from = request.sourceAccountId();
        if (!accounts.existsByIdAndUserId(from, owner)) {
            throw new TransferException(ACCOUNT_NOT_FOUND);
        }
        long to = accounts.idForNumber(request.destinationAccountNumber())
                .orElseThrow(() -> new TransferException(RECIPIENT_NOT_FOUND));
        if (from == to) {
            throw new TransferException(SELF_TRANSFER);
        }

        Account first = lock(Math.min(from, to));
        Account second = lock(Math.max(from, to));
        Account source = from < to ? first : second;
        Account destination = from < to ? second : first;
        if (source.getUserId() != owner) {
            throw new TransferException(ACCOUNT_NOT_FOUND);
        }

        // READ COMMITTED observes a winner that committed while we waited on its locks.
        var completed = ledger.find(owner, key);
        if (completed.isPresent()) {
            return replay(completed.get(), request);
        }

        BigDecimal amount = request.value();
        if (source.getBalance().compareTo(amount) < 0) {
            throw new TransferException(INSUFFICIENT_FUNDS);
        }
        if (destination.getBalance().add(amount).compareTo(MAX_BALANCE) > 0) {
            throw new TransferException(BALANCE_LIMIT_EXCEEDED);
        }
        source.debit(amount);
        destination.credit(amount);
        accounts.flush();
        ledger.append(source, destination, key, amount, request.description());
        return ledger.find(owner, key).orElseThrow().receipt();
    }

    private Account lock(long id) {
        return accounts.lockById(id).orElseThrow(() -> new TransferException(ACCOUNT_NOT_FOUND));
    }

    private TransferReceipt replay(TransferLedger.Entry entry, TransferRequest request) {
        var receipt = entry.receipt();
        if (entry.sourceId() != request.sourceAccountId()
                || !receipt.destinationAccountNumber().equals(request.destinationAccountNumber())
                || !receipt.amount().equals(request.value().toPlainString())
                || !Objects.equals(receipt.description(), request.description())) {
            throw new TransferException(IDEMPOTENCY_CONFLICT);
        }
        return receipt;
    }

    private boolean lockFailure(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof PessimisticLockingFailureException || cause instanceof QueryTimeoutException
                    || cause instanceof SQLException sql && (sql.getErrorCode() == 1205 || sql.getErrorCode() == 1213)) {
                return true;
            }
        }
        return false;
    }
}
