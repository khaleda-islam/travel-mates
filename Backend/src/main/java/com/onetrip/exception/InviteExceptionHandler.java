package com.onetrip.exception;

import com.onetrip.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class InviteExceptionHandler {

    @ExceptionHandler(InviteNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleInviteNotFound(
            InviteNotFoundException ex, HttpServletRequest request) {
        HttpStatus status = HttpStatus.NOT_FOUND;
        // The path contains the invite token, so it is not echoed back.
        return ResponseEntity.status(status).header("Cache-Control", "no-store")
                .body(new ApiErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
                        ex.getMessage(), "/api/v1/invites"));
    }
}
