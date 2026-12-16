package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.AccountActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface AccountActivityRepository extends JpaRepository<AccountActivity, Long> {

    boolean existsByTransactionId(String transactionId);

    @Query("select a from AccountActivity a where a.accountId = :accountId and a.occurredAt >= :from "
            + "and a.occurredAt <= :to and a.transactionId <> :excludeTxn order by a.occurredAt desc")
    List<AccountActivity> findHistory(@Param("accountId") String accountId, @Param("from") Instant from,
                                      @Param("to") Instant to, @Param("excludeTxn") String excludeTxn, Pageable pageable);
}
