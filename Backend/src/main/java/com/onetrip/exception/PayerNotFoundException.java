package com.onetrip.exception;

/** The payer is not an active member of the trip (FR-007: missing payer returns 404). */
public class PayerNotFoundException extends RuntimeException {

    public PayerNotFoundException() {
        super("We couldn't find that payer on this trip. Pick someone who is an active member.");
    }
}
