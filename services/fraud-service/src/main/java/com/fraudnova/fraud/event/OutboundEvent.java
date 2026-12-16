package com.fraudnova.fraud.event;

/** Internal Spring event: "please send this to Kafka once the database transaction has committed". */
public record OutboundEvent(String topic, String key, EventEnvelope<?> envelope) {
}
