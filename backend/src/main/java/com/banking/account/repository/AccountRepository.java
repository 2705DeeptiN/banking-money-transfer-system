package com.banking.account.repository;

import com.banking.account.entity.Account;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface AccountRepository extends Repository<Account, Long> {
    boolean existsByIdAndUserId(long id, long userId);

    @Query("select a.id from Account a where a.accountNumber = :number")
    Optional<Long> idForNumber(String number);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> lockById(long id);

    void flush();
    Account saveAndFlush(Account account);
    List<Account> findAllByUserIdOrderByIdAsc(long userId);
    Optional<Account> findByIdAndUserId(long id, long userId);
}
