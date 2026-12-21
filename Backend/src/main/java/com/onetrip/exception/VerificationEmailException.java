package com.onetrip.exception;

public class VerificationEmailException extends RuntimeException {

    public VerificationEmailException(Throwable cause) {
        super(
            "Verification email is temporarily unavailable. Please try again later.",
            cause
        );
    }
}
