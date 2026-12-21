package com.onetrip.exception;

/** A calendar event breaks a rule (time order or trip dates). Maps to 400 with plain-language guidance. */
public class InvalidCalendarEventException extends RuntimeException {

    private final String field;

    public InvalidCalendarEventException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
