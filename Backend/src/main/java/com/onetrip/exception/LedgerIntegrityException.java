package com.onetrip.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when the integrity of the ledger is compromised, such as when the sum of expense splits does not match the total expense amount.
 */

@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public class LedgerIntegrityException extends RuntimeException {

    public LedgerIntegrityException(String message) {
        super(message);
    }
}