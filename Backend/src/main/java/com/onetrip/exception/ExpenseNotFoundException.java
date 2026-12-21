package com.onetrip.exception;

/** The expense does not exist on this trip. */
public class ExpenseNotFoundException extends RuntimeException {
    public ExpenseNotFoundException() {
        super("We couldn't find that expense.");
    }
}
