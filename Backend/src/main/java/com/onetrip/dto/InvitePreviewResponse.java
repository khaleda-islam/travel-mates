package com.onetrip.dto;

import java.time.LocalDate;

/** Safe join-screen details: no member list, expenses or other private trip data. */
public record InvitePreviewResponse(String tripName, String destination, LocalDate startDate, LocalDate endDate) {
}
