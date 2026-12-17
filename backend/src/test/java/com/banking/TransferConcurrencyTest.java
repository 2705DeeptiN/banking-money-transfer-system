package com.banking;

import com.banking.account.entity.Account;
import com.banking.transaction.repository.TransferLedger;
import com.banking.transfer.dto.TransferReceipt;
import com.banking.transfer.dto.TransferRequest;
import com.banking.transfer.service.TransferException;
import com.banking.transfer.service.TransferService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import static com.banking.transfer.service.TransferException.Reason.*;
import static org.assertj.core.api.Assertions.*;

class TransferConcurrencyTest extends TransferFixture {
    private record Outcome(TransferReceipt receipt, TransferException.Reason failure) {}

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(15, TimeUnit.SECONDS);
        } catch (Exception failure) {
            throw new AssertionError("Workers did not reach the barrier", failure);
        }
    }

    private List<Outcome> race(int workers, IntFunction<TransferReceipt> operation) throws Exception {
        var start = new CyclicBarrier(workers);
        try (var pool = Executors.newFixedThreadPool(workers)) {
            var futures = IntStream.range(0, workers).mapToObj(index -> pool.submit(() -> {
                await(start);
                try {
                    return new Outcome(operation.apply(index), null);
                } catch (TransferException failure) {
                    return new Outcome(null, failure.reason);
                }
            })).toList();
            var results = new java.util.ArrayList<Outcome>();
            for (var future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    @Test
    void competingDebitsNeverOverdraw() throws Exception {
        var results = race(10, i -> transfers.transfer(owner, UUID.randomUUID(),
                request(source, destination, "200.00")));
        assertThat(results).filteredOn(r -> r.receipt() != null).hasSize(5);
        assertThat(results).filteredOn(r -> r.failure() == INSUFFICIENT_FUNDS).hasSize(5);
        assertThat(balance(source)).isZero();
        assertThat(balance(destination)).isEqualByComparingTo("1000");
        assertThat(count()).isEqualTo(5);
    }

    @Test
    void oppositeDirectionsConserveMoney() throws Exception {
        var otherAccount = open(other, "1000");
        var results = race(10, i -> i % 2 == 0
                ? transfers.transfer(owner, UUID.randomUUID(), request(source, otherAccount, "20.50"))
                : transfers.transfer(other, UUID.randomUUID(), request(otherAccount, source, "10.25")));
        assertThat(results).allMatch(r -> r.receipt() != null);
        assertThat(balance(source)).isEqualByComparingTo("948.75");
        assertThat(balance(otherAccount)).isEqualByComparingTo("1051.25");
        assertThat(balance(source).add(balance(otherAccount))).isEqualByComparingTo("2000");
        assertThat(count()).isEqualTo(10);
    }

    @Test
    void simultaneousExactBalanceDuplicatesAllSeeSameReceipt() throws Exception {
        var results = race(8, i -> transfers.transfer(owner, key, request(source, destination, "1000")));
        assertThat(results).allMatch(r -> r.receipt() != null).containsOnly(results.getFirst());
        assertThat(balance(source)).isZero();
        assertThat(balance(destination)).isEqualByComparingTo("1000");
        assertThat(count()).isOne();
    }

    @Test
    void disjointPairsCollideOnUniqueKeyAndOnlyWinnerKeepsBalanceChanges() throws Exception {
        var secondSource = open(owner, "300");
        var secondDestination = open(other, "0");
        var bothFlushed = new CyclicBarrier(2);
        var coordinated = new TransferLedger(jdbc) {
            @Override
            public void append(Account from, Account to, UUID id, BigDecimal value, String description) {
                // Both transactions have flushed the debits and credits before either inserts.
                await(bothFlushed);
                super.append(from, to, id, value, description);
            }
        };
        var service = new TransferService(repository, coordinated, manager);
        TransferRequest first = request(source, destination, "400");
        TransferRequest second = request(secondSource, secondDestination, "25");
        var results = race(2, i -> service.transfer(owner, key, i == 0 ? first : second));
        assertThat(results).filteredOn(r -> r.failure() == IDEMPOTENCY_CONFLICT).hasSize(1);
        boolean firstWon = results.getFirst().receipt() != null;
        var winner = results.get(firstWon ? 0 : 1).receipt();
        assertThat(winner).isNotNull().isEqualTo(transfers.transfer(owner, key, firstWon ? first : second));
        assertThat(balance(source)).isEqualByComparingTo(firstWon ? "600" : "1000");
        assertThat(balance(destination)).isEqualByComparingTo(firstWon ? "400" : "0");
        assertThat(balance(secondSource)).isEqualByComparingTo(firstWon ? "300" : "275");
        assertThat(balance(secondDestination)).isEqualByComparingTo(firstWon ? "0" : "25");
        assertThat(count()).isOne();
    }

    @Test
    void failureAfterInsertRollsBackBothBalancesAndRecord() {
        var failing = new TransferLedger(jdbc) {
            @Override
            public void append(Account from, Account to, UUID id, BigDecimal value, String description) {
                super.append(from, to, id, value, description);
                throw new IllegalStateException("Forced failure after ledger insert");
            }
        };
        var service = new TransferService(repository, failing, manager);
        var body = request(source, destination, "125");
        assertThatThrownBy(() -> service.transfer(owner, key, body))
                .isInstanceOf(IllegalStateException.class).hasMessage("Forced failure after ledger insert");
        assertThat(balance(source)).isEqualByComparingTo("1000");
        assertThat(balance(destination)).isZero();
        assertThat(count()).isZero();
        transfers.transfer(owner, key, body);
        assertThat(count()).isOne();
    }

    @Test
    void realLockTimeoutIsRetryableAndDoesNotSpendFunds() {
        var body = request(source, destination, "125");
        new TransactionTemplate(manager).executeWithoutResult(status -> {
            repository.lockById(source.id()).orElseThrow();
            // The service uses its own transaction and therefore a second connection.
            assertThatThrownBy(() -> transfers.transfer(owner, key, body))
                    .isInstanceOfSatisfying(TransferException.class,
                            error -> assertThat(error.reason).isEqualTo(TRANSFER_TEMPORARILY_UNAVAILABLE));
        });
        assertThat(balance(source)).isEqualByComparingTo("1000");
        assertThat(balance(destination)).isZero();
        assertThat(count()).isZero();
        transfers.transfer(owner, key, body);
        assertThat(count()).isOne();
    }
}
