package com.onetrip.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * The details of a trip, used both to create a trip and to edit one. The destination is chosen from
 * the standard country and city lists, so it is sent as ids and never as free text.
 */
public record CreateTripRequest(
    @NotBlank(message = "Trip name is required")
    @Size(max = 100, message = "Trip name must be under 100 characters")
    String name,

    Long countryId,
    Long cityId,
    LocalDate startDate,
    LocalDate endDate
) {
    // A city only makes sense inside a country (the dropdown for it opens after the country is chosen).
    @AssertTrue(message = "Choose a country before choosing a city")
    public boolean isCountrySetWhenCityIs() {
        return cityId == null || countryId != null;
    }

    // FR-026: an invalid date range returns 400. An end date needs a start date (team decision).
    @AssertTrue(message = "Add a start date too, or clear the end date")
    public boolean isStartDateSetWhenEndDateIs() {
        return endDate == null || startDate != null;
    }

    @AssertTrue(message = "The end date can't be before the start date")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }
}
