package com.onetrip.exception;

/**
 * The expense request body cannot be accepted as sent (FR-007: custom splits are not supported,
 * the amount must be a whole number of cents). Maps to 400.
 */
public class InvalidExpenseRequestException extends RuntimeException {

    public InvalidExpenseRequestException(String message) {
        super(message);
    }
}
