package com.onetrip.exception;

/** The country or city sent with a trip is unknown, or the city is not in the chosen country. */
public class InvalidLocationException extends RuntimeException {
    public InvalidLocationException(String message) {
        super(message);
    }
}
