package com.onetrip.controller;

import com.onetrip.dto.CityResponse;
import com.onetrip.dto.CountryResponse;
import com.onetrip.service.LocationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The standard country and city lists behind the dropdowns on the trip form. */
@RestController
@RequestMapping("/api/v1/locations")
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @GetMapping("/countries")
    public ResponseEntity<List<CountryResponse>> listCountries() {
        return ResponseEntity.ok(locationService.listCountries());
    }

    @GetMapping("/countries/{countryId}/cities")
    public ResponseEntity<List<CityResponse>> listCities(@PathVariable Long countryId) {
        return ResponseEntity.ok(locationService.listCities(countryId));
    }
}
