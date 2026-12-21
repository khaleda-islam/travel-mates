package com.onetrip.dto;

import java.util.List;

/** Paginated events; field names match the trips page so clients read `content` the same way. */
public record CalendarEventPageResponse(
        List<CalendarEventResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
