package com.onetrip.exception;

/** The invite token is unknown, revoked or expired (FR-005: returns 404). */
public class InviteNotFoundException extends RuntimeException {
    public InviteNotFoundException() {
        super("This invitation link is no longer valid. Ask the trip organizer for a new one.");
    }
}
