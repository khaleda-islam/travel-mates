package com.onetrip.exception;

public class InvalidVerificationTokenException extends RuntimeException {
    public InvalidVerificationTokenException() {
        super("This verification link is invalid, expired, or already used. If you already verified your email, log in.");
    }
}
