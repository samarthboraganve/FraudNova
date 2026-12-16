package com.fraudnova.transaction.exception;

/** Maps to HTTP 400 (a business rule was violated). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
