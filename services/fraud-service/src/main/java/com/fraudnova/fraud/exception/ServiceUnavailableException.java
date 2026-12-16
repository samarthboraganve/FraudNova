package com.fraudnova.fraud.exception;

/** Maps to HTTP 503: an optional dependency (ML service, AI assistant) cannot answer right now. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
