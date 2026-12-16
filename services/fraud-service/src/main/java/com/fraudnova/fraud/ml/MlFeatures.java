package com.fraudnova.fraud.ml;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Feature vector sent to the Python ML service. The field names are the JSON contract with
 * ml-service (see docs/ML_CONTRACT.md); counts include the transaction being scored.
 */
public record MlFeatures(
        double amount,
        double amountToAvgRatio,
        int hourOfDay,
        int dayOfWeek,
        int txnCount10m,
        int txnCount1h,
        int txnCount24h,
        int failedAttempts1h,
        boolean newDevice,
        boolean countryMismatch,
        String merchantCategory) {

    /** Stored as JSON in fraud_assessments.ml_features. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("amount", amount);
        m.put("amountToAvgRatio", amountToAvgRatio);
        m.put("hourOfDay", hourOfDay);
        m.put("dayOfWeek", dayOfWeek);
        m.put("txnCount10m", txnCount10m);
        m.put("txnCount1h", txnCount1h);
        m.put("txnCount24h", txnCount24h);
        m.put("failedAttempts1h", failedAttempts1h);
        m.put("newDevice", newDevice);
        m.put("countryMismatch", countryMismatch);
        m.put("merchantCategory", merchantCategory);
        return m;
    }

    /** Rebuilds the vector from the stored JSON (numbers may come back as Integer or Double). */
    public static MlFeatures fromMap(Map<String, Object> m) {
        return new MlFeatures(
                number(m, "amount").doubleValue(),
                number(m, "amountToAvgRatio").doubleValue(),
                number(m, "hourOfDay").intValue(),
                number(m, "dayOfWeek").intValue(),
                number(m, "txnCount10m").intValue(),
                number(m, "txnCount1h").intValue(),
                number(m, "txnCount24h").intValue(),
                number(m, "failedAttempts1h").intValue(),
                flag(m, "newDevice"),
                flag(m, "countryMismatch"),
                m.get("merchantCategory") == null ? null : String.valueOf(m.get("merchantCategory")));
    }

    private static Number number(Map<String, Object> m, String key) {
        if (m.get(key) instanceof Number n) {
            return n;
        }
        throw new IllegalArgumentException("Stored ML features are missing '" + key + "'");
    }

    private static boolean flag(Map<String, Object> m, String key) {
        if (m.get(key) instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException("Stored ML features are missing '" + key + "'");
    }
}
