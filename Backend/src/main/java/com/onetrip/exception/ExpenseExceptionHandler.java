package com.onetrip.exception;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.onetrip.controller.ExpenseController;
import com.onetrip.controller.CalendarController;
import com.onetrip.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

/**
 * Errors specific to the expense endpoint. A missing trip is already mapped to 404 by
 * CalendarExceptionHandler and bean-validation errors to 400 by RegistrationExceptionHandler.
 */
@RestControllerAdvice(assignableTypes = {ExpenseController.class, CalendarController.class})
public class ExpenseExceptionHandler {

    private static final int MAX_CAUSE_DEPTH = 10;

    @ExceptionHandler(PayerNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handlePayerNotFound(
            PayerNotFoundException ex, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(ExpenseNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleExpenseNotFound(
            ExpenseNotFoundException ex, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(InvalidExpenseRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidExpense(
            InvalidExpenseRequestException ex, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    /**
     * Jackson may wrap our own exception inside its mapping exception, so look through the cause
     * chain first. Anything else (bad JSON, unreadable date, bad id) gets a plain-language message.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        String field = null;
        Throwable current = ex;
        for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
            if (current instanceof InvalidExpenseRequestException invalid) {
                return error(HttpStatus.BAD_REQUEST, invalid.getMessage(), request);
            }
            if (field == null && current instanceof JsonMappingException mapping
                    && !mapping.getPath().isEmpty()) {
                field = mapping.getPath().get(0).getFieldName();
            }
            current = current.getCause();
        }
        String message = field == null
                ? "We couldn't read this request. Check the fields and try again."
                : "Check the value for \"" + field + "\" and try again.";
        return error(HttpStatus.BAD_REQUEST, message, request);
    }

    private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(), status.value(), status.getReasonPhrase(), message, request.getRequestURI()));
    }
}
