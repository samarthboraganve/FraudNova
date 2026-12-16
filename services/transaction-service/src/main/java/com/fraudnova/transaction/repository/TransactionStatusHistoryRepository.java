package com.fraudnova.transaction.repository;

import com.fraudnova.transaction.entity.TransactionStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransactionStatusHistoryRepository extends JpaRepository<TransactionStatusHistory, Long> {

    List<TransactionStatusHistory> findByTransactionPkOrderByChangedAtAsc(Long transactionPk);
}
