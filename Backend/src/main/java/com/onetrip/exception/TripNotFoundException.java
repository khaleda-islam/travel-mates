package com.onetrip.exception;

/** The trip does not exist (FR-013: missing trip returns 404). */
public class TripNotFoundException extends RuntimeException {
    public TripNotFoundException() {
        super("We couldn't find this trip.");
    }
}
