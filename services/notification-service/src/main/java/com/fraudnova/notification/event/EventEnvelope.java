package com.fraudnova.notification.event;

import java.time.Instant;
import java.util.UUID;

/** Every Kafka message is wrapped in this envelope so consumers can deduplicate (eventId) and evolve (version). */
public record EventEnvelope<T>(String eventId, String eventType, Instant occurredAt, int version, T payload) {

    public static <T> EventEnvelope<T> of(String eventType, T payload) {
        return new EventEnvelope<>(UUID.randomUUID().toString(), eventType, Instant.now(), 1, payload);
    }
}
