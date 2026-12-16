# FraudNova Database Design (Phase 2)

Migrations live in each service at `src/main/resources/db/migration` and are applied by Flyway on startup.
Rule: **never edit a migration that has already run.** Add a new `V<n>__description.sql` instead.

| Database | Owner | Tables |
|---|---|---|
| users_db | user-service | roles, users, user_roles, audit_logs |
| transactions_db | transaction-service | transactions, transaction_status_history |
| fraud_db | fraud-service | fraud_rules, risk_policy_settings, account_activity, fraud_assessments, assessment_rule_matches, fraud_alerts, investigation_cases, case_notes, audit_logs |
| notifications_db | notification-service | notifications, notification_reads |

## Refinements to the Phase 0 plan
- `users.account_ref`: each user gets a synthetic payment account id, carried in the JWT, used as `transactions.account_id`.
- `risk_policy_settings`: stores configurable weights, thresholds and decision mapping.
- `assessment_rule_matches.rule_code`: snapshot of the rule key so history stays readable if rules change.
- `notification_reads`: per-user read state for role-wide alerts.
- `fraud_alerts.assessment_id` and `investigation_cases.alert_id` are UNIQUE: one alert per assessment, one case per alert.

## Integrity guarantees enforced by the database
- Unique `transaction_id` (transactions, account_activity, fraud_assessments) and `source_event_id` (notifications) make Kafka consumers idempotent.
- CHECK constraints restrict status, category, decision, channel, score ranges and positive amounts.
- Foreign keys exist only inside one database. Cross-service links (`user_id`, `transaction_id`, `author_id`) are plain columns.

## Index rationale
| Index | Query it serves |
|---|---|
| transactions(account_id, occurred_at) | velocity rules, account history |
| transactions(user_id, created_at) | "my transactions" list |
| transactions(status, created_at) | dashboard counts and filtered lists |
| account_activity(account_id, occurred_at) | rapid / frequent / failed-attempt / location rules |
| account_activity(account_id, device_id) | device history features for ML |
| fraud_assessments(risk_category, detected_at) | risk analytics, high-risk lists |
| fraud_alerts(status, created_at) | alert queue |
| notifications(recipient_role, created_at) | analyst notification feed |

## Added in Batch 3

`fraud-service` migration `V3__store_ml_features.sql` adds `fraud_assessments.ml_features` (JSON, nullable): the exact 11-feature
vector the ML model saw. SHAP explanations and the AI assistant use it, so they describe what the model really saw instead of
recomputing features from history that may have changed. Assessments created before V3 have `NULL` there and report
"features were not stored".
