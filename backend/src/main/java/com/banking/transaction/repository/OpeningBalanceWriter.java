package com.banking.transaction.repository;

import com.banking.transaction.entity.OpeningBalance;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

@Repository
public class OpeningBalanceWriter {
    private final EntityManager entityManager;

    public OpeningBalanceWriter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public void append(OpeningBalance entry) {
        entityManager.persist(entry);
    }
}
