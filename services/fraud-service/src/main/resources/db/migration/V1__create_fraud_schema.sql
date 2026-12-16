-- fraud_db: rules, policy, private activity history, assessments, alerts and investigations.
-- transaction_id / analyst ids are references to other services (no cross-database FK).

CREATE TABLE fraud_rules (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(60)  NOT NULL,                 -- stable key used by the rule engine
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500) NOT NULL,
    weight      INT          NOT NULL,                 -- points added to the rule score when the rule matches
    parameters  JSON         NOT NULL,                 -- rule-specific thresholds, editable by admins
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_fraud_rules_code UNIQUE (code),
    CONSTRAINT ck_fraud_rules_weight CHECK (weight BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE risk_policy_settings (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    setting_key   VARCHAR(60)  NOT NULL,
    setting_value VARCHAR(100) NOT NULL,
    description   VARCHAR(255) NOT NULL,
    updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_policy_key UNIQUE (setting_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- The fraud service's own copy of the activity it needs for velocity / location / failure rules.
-- Built from transaction.created events so we never read transactions_db.
CREATE TABLE account_activity (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    transaction_id VARCHAR(40)   NOT NULL,
    account_id     VARCHAR(40)   NOT NULL,
    amount         DECIMAL(15,2) NOT NULL,
    country        CHAR(2)       NOT NULL,
    city           VARCHAR(80)   NOT NULL,
    device_id      VARCHAR(64)   NULL,
    payment_status VARCHAR(15)   NOT NULL,
    occurred_at    DATETIME(3)   NOT NULL,
    created_at     DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_activity_txn UNIQUE (transaction_id),     -- makes the Kafka consumer idempotent
    INDEX idx_activity_account_time   (account_id, occurred_at),
    INDEX idx_activity_account_device (account_id, device_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE fraud_assessments (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    transaction_id   VARCHAR(40)   NOT NULL,
    account_id       VARCHAR(40)   NOT NULL,
    rule_score       INT           NOT NULL,
    ml_probability   DECIMAL(5,4)  NULL,                    -- NULL when the ML service was unavailable
    ml_model_version VARCHAR(30)   NULL,
    ml_available     BOOLEAN       NOT NULL,
    final_score      INT           NOT NULL,
    risk_category    VARCHAR(10)   NOT NULL,
    decision         VARCHAR(10)   NOT NULL,
    explanation      TEXT          NOT NULL,
    detected_at      DATETIME(3)   NOT NULL,
    created_at       DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at       DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_assessment_txn UNIQUE (transaction_id),   -- one assessment per transaction
    CONSTRAINT ck_assessment_rule_score  CHECK (rule_score  BETWEEN 0 AND 100),
    CONSTRAINT ck_assessment_final_score CHECK (final_score BETWEEN 0 AND 100),
    CONSTRAINT ck_assessment_ml_prob     CHECK (ml_probability IS NULL OR ml_probability BETWEEN 0 AND 1),
    CONSTRAINT ck_assessment_category    CHECK (risk_category IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_assessment_decision    CHECK (decision IN ('ALLOW', 'REVIEW', 'BLOCK')),
    INDEX idx_assessment_category_time (risk_category, detected_at),
    INDEX idx_assessment_decision_time (decision, detected_at),
    INDEX idx_assessment_account       (account_id),
    INDEX idx_assessment_detected      (detected_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE assessment_rule_matches (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    assessment_id BIGINT       NOT NULL,
    rule_id       BIGINT       NOT NULL,
    rule_code     VARCHAR(60)  NOT NULL,                    -- snapshot, stays readable if the rule is later renamed
    points_added  INT          NOT NULL,
    detail        VARCHAR(255) NOT NULL,                    -- human-readable reason, e.g. "6 transactions in 10 minutes"
    PRIMARY KEY (id),
    CONSTRAINT fk_match_assessment FOREIGN KEY (assessment_id) REFERENCES fraud_assessments (id) ON DELETE CASCADE,
    CONSTRAINT fk_match_rule       FOREIGN KEY (rule_id)       REFERENCES fraud_rules (id)       ON DELETE RESTRICT,
    INDEX idx_match_assessment (assessment_id),
    INDEX idx_match_rule       (rule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE fraud_alerts (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    assessment_id BIGINT      NOT NULL,
    severity      VARCHAR(10) NOT NULL,
    status        VARCHAR(15) NOT NULL DEFAULT 'OPEN',
    created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_alert_assessment UNIQUE (assessment_id),  -- at most one alert per assessment
    CONSTRAINT fk_alert_assessment FOREIGN KEY (assessment_id) REFERENCES fraud_assessments (id) ON DELETE CASCADE,
    CONSTRAINT ck_alert_severity CHECK (severity IN ('MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_alert_status   CHECK (status IN ('OPEN', 'INVESTIGATING', 'CLOSED')),
    INDEX idx_alert_status_time   (status, created_at),
    INDEX idx_alert_severity_time (severity, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE investigation_cases (
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    alert_id            BIGINT      NOT NULL,
    assigned_analyst_id BIGINT      NULL,                   -- user id owned by user-service
    verdict             VARCHAR(15) NOT NULL DEFAULT 'UNDECIDED',
    opened_at           DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    closed_at           DATETIME(3) NULL,
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_case_alert UNIQUE (alert_id),
    CONSTRAINT fk_case_alert FOREIGN KEY (alert_id) REFERENCES fraud_alerts (id) ON DELETE CASCADE,
    CONSTRAINT ck_case_verdict CHECK (verdict IN ('UNDECIDED', 'FRAUD', 'LEGITIMATE')),
    INDEX idx_case_analyst (assigned_analyst_id, verdict)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE case_notes (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    case_id    BIGINT      NOT NULL,
    author_id  BIGINT      NOT NULL,                        -- user id owned by user-service
    note       TEXT        NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT fk_note_case FOREIGN KEY (case_id) REFERENCES investigation_cases (id) ON DELETE CASCADE,
    INDEX idx_note_case_time (case_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_logs (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    actor_id   BIGINT       NULL,                           -- NULL for system actions
    action     VARCHAR(60)  NOT NULL,                       -- e.g. CASE_OPENED, VERDICT_SET, RULE_UPDATED
    entity_ref VARCHAR(80)  NULL,                           -- e.g. case:42, rule:HIGH_AMOUNT
    details    VARCHAR(500) NULL,
    created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    INDEX idx_audit_actor_time  (actor_id, created_at),
    INDEX idx_audit_entity      (entity_ref),
    INDEX idx_audit_action_time (action, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
