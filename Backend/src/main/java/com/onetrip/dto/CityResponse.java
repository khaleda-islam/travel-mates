package com.onetrip.dto;

import com.onetrip.model.City;

/** One option in the city dropdown. */
public record CityResponse(Long id, String name) {

    public static CityResponse fromEntity(City city) {
        return new CityResponse(city.getId(), city.getName());
    }
}
