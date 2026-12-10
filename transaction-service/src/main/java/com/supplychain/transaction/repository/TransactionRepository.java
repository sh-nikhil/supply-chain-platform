package com.supplychain.transaction.repository;

import com.supplychain.transaction.domain.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data generates the implementation at startup:
 * save(), findById(), findAll(Pageable), delete()... come from JpaRepository.
 * Custom finders are derived from the method name.
 */
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    // -> SELECT * FROM transactions WHERE idempotency_key = ?
    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);
}
