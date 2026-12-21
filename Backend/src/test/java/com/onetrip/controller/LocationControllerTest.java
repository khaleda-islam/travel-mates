package com.onetrip.controller;

import com.onetrip.dto.CityResponse;
import com.onetrip.dto.CountryResponse;
import com.onetrip.exception.LocationNotFoundException;
import com.onetrip.service.LocationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LocationController.class)
@AutoConfigureMockMvc(addFilters = false)
class LocationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LocationService locationService;

    @Test
    @DisplayName("GET countries returns the country list")
    @WithMockUser
    void listCountries() throws Exception {
        when(locationService.listCountries()).thenReturn(List.of(
                new CountryResponse(1L, "CA", "Canada"),
                new CountryResponse(2L, "PT", "Portugal")));

        mockMvc.perform(get("/api/v1/locations/countries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].isoCode").value("CA"))
                .andExpect(jsonPath("$[1].name").value("Portugal"));
    }

    @Test
    @DisplayName("GET cities returns the cities of a country")
    @WithMockUser
    void listCities() throws Exception {
        when(locationService.listCities(1L)).thenReturn(List.of(new CityResponse(10L, "Calgary")));

        mockMvc.perform(get("/api/v1/locations/countries/{id}/cities", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].name").value("Calgary"));
    }

    @Test
    @DisplayName("GET cities returns 404 for a country that is not in the list")
    @WithMockUser
    void listCities_UnknownCountry() throws Exception {
        when(locationService.listCities(99L)).thenThrow(new LocationNotFoundException());

        mockMvc.perform(get("/api/v1/locations/countries/{id}/cities", 99L))
                .andExpect(status().isNotFound());
    }
}
