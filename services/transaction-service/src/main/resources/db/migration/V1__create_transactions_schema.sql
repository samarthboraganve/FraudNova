-- transactions_db: payment records and their status history.
-- user_id / account_id are plain references to data owned by user-service (no cross-database FK).

CREATE TABLE transactions (
    id                     BIGINT        NOT NULL AUTO_INCREMENT,
    transaction_id         VARCHAR(40)   NOT NULL,            -- public id, e.g. TXN-<uuid>
    user_id                BIGINT        NOT NULL,
    account_id             VARCHAR(40)   NOT NULL,
    payment_instrument_ref VARCHAR(64)   NOT NULL,            -- synthetic token, never a real card number
    masked_instrument      VARCHAR(20)   NOT NULL,            -- display only, e.g. **** 4821
    amount                 DECIMAL(15,2) NOT NULL,
    currency               CHAR(3)       NOT NULL DEFAULT 'INR',
    merchant_name          VARCHAR(120)  NOT NULL,
    merchant_category      VARCHAR(40)   NOT NULL,
    country                CHAR(2)       NOT NULL,            -- ISO 3166-1 alpha-2
    city                   VARCHAR(80)   NOT NULL,
    device_id              VARCHAR(64)   NULL,
    channel                VARCHAR(20)   NOT NULL,
    payment_status         VARCHAR(15)   NOT NULL,            -- did the simulated payment itself succeed?
    status                 VARCHAR(20)   NOT NULL DEFAULT 'UNDER_ANALYSIS',  -- fraud-review lifecycle
    occurred_at            DATETIME(3)   NOT NULL,
    created_at             DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at             DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_transactions_txn_id UNIQUE (transaction_id),
    CONSTRAINT ck_transactions_amount  CHECK (amount > 0),
    CONSTRAINT ck_transactions_payment CHECK (payment_status IN ('SUCCESS', 'FAILED')),
    CONSTRAINT ck_transactions_status  CHECK (status IN ('UNDER_ANALYSIS', 'APPROVED', 'FLAGGED', 'BLOCKED')),
    CONSTRAINT ck_transactions_channel CHECK (channel IN ('WEB', 'MOBILE', 'POS', 'ATM')),
    INDEX idx_txn_account_time (account_id, occurred_at),
    INDEX idx_txn_user_time    (user_id, created_at),
    INDEX idx_txn_status_time  (status, created_at),
    INDEX idx_txn_created      (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE transaction_status_history (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    transaction_pk BIGINT       NOT NULL,
    old_status     VARCHAR(20)  NULL,                          -- NULL for the first entry
    new_status     VARCHAR(20)  NOT NULL,
    reason         VARCHAR(255) NULL,
    changed_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT fk_status_history_txn FOREIGN KEY (transaction_pk) REFERENCES transactions (id) ON DELETE CASCADE,
    INDEX idx_status_history_txn_time (transaction_pk, changed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
