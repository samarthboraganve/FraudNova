package com.fraudnova.transaction.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Self-healing: if a Kafka publish was lost, the transaction is announced again a few minutes later. */
@Component
public class StuckTransactionRepublisher {

    private static final Logger log = LoggerFactory.getLogger(StuckTransactionRepublisher.class);

    private final TransactionService transactionService;
    private final Duration minAge;

    public StuckTransactionRepublisher(TransactionService transactionService,
                                       @Value("${app.republish.min-age-minutes:2}") long minAgeMinutes) {
        this.transactionService = transactionService;
        this.minAge = Duration.ofMinutes(minAgeMinutes);
    }

    @Scheduled(fixedDelayString = "${app.republish.interval-ms:300000}", initialDelayString = "${app.republish.interval-ms:300000}")
    public void republish() {
        int count = transactionService.republishStuck(minAge);
        if (count > 0) {
            log.warn("Re-published {} transaction(s) still waiting for a fraud decision", count);
        }
    }
}
