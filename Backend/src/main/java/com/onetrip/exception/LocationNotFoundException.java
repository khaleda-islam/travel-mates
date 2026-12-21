package com.onetrip.exception;

/** The requested country is not in the standard location list. */
public class LocationNotFoundException extends RuntimeException {
    public LocationNotFoundException() {
        super("We couldn't find that country.");
    }
}
