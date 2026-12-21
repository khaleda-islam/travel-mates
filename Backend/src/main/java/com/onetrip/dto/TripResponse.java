package com.onetrip.dto;

import com.onetrip.model.City;
import com.onetrip.model.Country;
import com.onetrip.model.TripEntity;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A trip as the API returns it. {@code destination} is the ready-to-show text; the country and city
 * fields carry the ids the edit form needs. {@code role} is the caller's role on the trip and is only
 * filled in when a single trip is opened or created.
 */
public record TripResponse(
    UUID id,
    String name,
    String destination,
    Long countryId,
    String countryName,
    Long cityId,
    String cityName,
    LocalDate startDate,
    LocalDate endDate,
    Instant createdAt,
    String role
) {
    /** A trip without a standard location or a role. */
    public TripResponse(UUID id, String name, String destination, LocalDate startDate,
                        LocalDate endDate, Instant createdAt) {
        this(id, name, destination, null, null, null, null, startDate, endDate, createdAt, null);
    }

    public static TripResponse fromEntity(TripEntity entity) {
        return fromEntity(entity, null);
    }

    public static TripResponse fromEntity(TripEntity entity, String role) {
        Country country = entity.getCountry();
        City city = entity.getCity();
        return new TripResponse(
            entity.getId(),
            entity.getName(),
            entity.getDestinationLabel(),
            country == null ? null : country.getId(),
            country == null ? null : country.getName(),
            city == null ? null : city.getId(),
            city == null ? null : city.getName(),
            entity.getStartDate(),
            entity.getEndDate(),
            entity.getCreatedAt(),
            role
        );
    }
}
