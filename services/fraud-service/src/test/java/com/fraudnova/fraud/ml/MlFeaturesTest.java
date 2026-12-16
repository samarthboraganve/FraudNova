package com.fraudnova.fraud.ml;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MlFeaturesTest {

    private final MlFeatures sample = new MlFeatures(90000.0, 12.4, 3, 5, 6, 7, 9, 3, true, true, "ELECTRONICS");

    @Test
    void roundTripsThroughTheStoredMap() {
        assertEquals(sample, MlFeatures.fromMap(sample.toMap()));
    }

    @Test
    void mapUsesTheContractFieldNames() {
        assertEquals(List.of("amount", "amountToAvgRatio", "hourOfDay", "dayOfWeek", "txnCount10m", "txnCount1h",
                "txnCount24h", "failedAttempts1h", "newDevice", "countryMismatch", "merchantCategory"),
                List.copyOf(sample.toMap().keySet()));
    }

    @Test
    void acceptsTheNumberTypesJsonDeserialisationProduces() {
        Map<String, Object> m = new HashMap<>(sample.toMap());
        m.put("amount", 90000);          // Jackson gives Integer for whole numbers
        m.put("amountToAvgRatio", 12);
        m.put("hourOfDay", 3.0);         // or Double
        assertEquals(sample.amount(), MlFeatures.fromMap(m).amount());
        assertEquals(3, MlFeatures.fromMap(m).hourOfDay());
    }

    @Test
    void nullCategoryIsPreserved() {
        Map<String, Object> m = new HashMap<>(sample.toMap());
        m.put("merchantCategory", null);
        assertNull(MlFeatures.fromMap(m).merchantCategory());
    }

    @Test
    void missingOrWrongTypedFieldsAreRejectedWithAClearMessage() {
        Map<String, Object> missing = new HashMap<>(sample.toMap());
        missing.remove("txnCount1h");
        assertEquals("Stored ML features are missing 'txnCount1h'",
                assertThrows(IllegalArgumentException.class, () -> MlFeatures.fromMap(missing)).getMessage());
        Map<String, Object> wrong = new HashMap<>(sample.toMap());
        wrong.put("newDevice", "yes");
        assertThrows(IllegalArgumentException.class, () -> MlFeatures.fromMap(wrong));
    }
}
