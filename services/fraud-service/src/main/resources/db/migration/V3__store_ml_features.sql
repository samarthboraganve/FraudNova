-- Keep the exact feature vector the ML model saw, so explanations (SHAP) and the AI assistant can be reproduced later
-- without recomputing features from history that may have changed since.
ALTER TABLE fraud_assessments ADD COLUMN ml_features JSON NULL;
