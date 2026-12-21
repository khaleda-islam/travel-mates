package com.onetrip.dto;

import com.onetrip.model.Country;

/** One option in the country dropdown. */
public record CountryResponse(Long id, String isoCode, String name) {

    public static CountryResponse fromEntity(Country country) {
        return new CountryResponse(country.getId(), country.getIsoCode(), country.getName());
    }
}
