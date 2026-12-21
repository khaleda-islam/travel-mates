package com.onetrip.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;  

@ResponseStatus (value = HttpStatus.UNAUTHORIZED, reason = "Unauthenticated")
public class UnauthenticatedException extends RuntimeException {
    public UnauthenticatedException(String message) {
        super(message);
    }
}   