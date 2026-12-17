package com.banking.account.repository;

import com.banking.account.entity.Account;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface AccountRepository extends Repository<Account, Long> {
    Account saveAndFlush(Account account);
    List<Account> findAllByUserIdOrderByIdAsc(long userId);
    Optional<Account> findByIdAndUserId(long id, long userId);
}
