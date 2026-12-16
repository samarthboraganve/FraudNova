package com.fraudnova.notification.event;

/** A message that can never be processed (bad JSON); never retried, goes straight to the dead-letter topic. */
public class EventParseException extends RuntimeException {

    public EventParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
