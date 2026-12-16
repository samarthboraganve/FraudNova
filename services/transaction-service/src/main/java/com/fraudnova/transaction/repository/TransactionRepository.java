package com.fraudnova.transaction.repository;

import com.fraudnova.transaction.entity.Transaction;
import com.fraudnova.transaction.entity.TransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByTransactionId(String transactionId);

    long countByStatus(TransactionStatus status);

    /** null when there are no rows. */
    @Query("select sum(t.amount) from Transaction t")
    BigDecimal sumAmount();

    List<Transaction> findTop50ByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(TransactionStatus status, Instant before);
}
