package com.onetrip.dto;

public record EventWithExpenseResponse(
        CalendarEventResponse event,
        ExpenseResponse expense
) {
}
