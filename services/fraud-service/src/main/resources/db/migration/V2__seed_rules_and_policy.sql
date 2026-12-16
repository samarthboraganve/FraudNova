-- Default rules. Rule weights may add up to more than 100; the engine clamps the rule score to 100.
INSERT INTO fraud_rules (code, name, description, weight, parameters, enabled) VALUES
('HIGH_AMOUNT',
 'Unusually high amount',
 'Amount exceeds an absolute limit, or is many times the account''s recent average.',
 25, '{"amountThreshold": 50000, "avgMultiplier": 5.0, "lookbackDays": 30}', TRUE),
('RAPID_TRANSACTIONS',
 'Multiple transactions in a short period',
 'More than the allowed number of transactions from one account inside a short window.',
 20, '{"windowMinutes": 10, "maxCount": 5}', TRUE),
('REPEATED_SAME_AMOUNT',
 'Repeated identical transactions',
 'The same account repeats the same amount several times within a window.',
 15, '{"windowMinutes": 60, "minRepeats": 3}', TRUE),
('UNUSUAL_LOCATION',
 'Unusual location',
 'Transaction country differs from the countries seen in the account''s recent history.',
 20, '{"lookbackDays": 30}', TRUE),
('FAILED_ATTEMPTS',
 'Multiple failed payment attempts',
 'Several failed payments from one account inside a window.',
 25, '{"windowMinutes": 60, "maxFailures": 3}', TRUE),
('HIGH_FREQUENCY',
 'Suspicious transaction frequency',
 'Daily transaction count far above what is normal for the account.',
 15, '{"windowHours": 24, "maxCount": 20}', TRUE);

-- Default decision policy. All values are editable at runtime through the admin API (later phase).
INSERT INTO risk_policy_settings (setting_key, setting_value, description) VALUES
('weight.rule',                  '0.60',     'Weight of the rule score in the final score'),
('weight.ml',                    '0.40',     'Weight of the ML probability (x100) in the final score'),
('threshold.medium',             '30',       'Minimum final score for MEDIUM risk'),
('threshold.high',               '60',       'Minimum final score for HIGH risk'),
('threshold.critical',           '80',       'Minimum final score for CRITICAL risk'),
('decision.review.min_category', 'MEDIUM',   'From this category upward the decision is at least REVIEW'),
('decision.block.min_category',  'CRITICAL', 'From this category upward the decision is BLOCK'),
('ml.enabled',                   'true',     'If false, only rule-based scoring is used'),
('ml.timeout_ms',                '2000',     'Timeout for calls to the ML service');
