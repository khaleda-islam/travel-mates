package com.onetrip.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks the bundled country and city files, since a bad line would stop the backend from starting. */
class LocationSeederTest {

    @Test
    @DisplayName("every country line has a two-letter code and a name, and no code repeats")
    void countriesFileIsValid() {
        List<LocationSeeder.Row> countries = LocationSeeder.readRows(LocationSeeder.COUNTRIES_FILE);

        assertThat(countries).hasSizeGreaterThan(200);
        assertThat(countries).allSatisfy(row -> {
            assertThat(row.isoCode()).matches("[A-Z]{2}");
            assertThat(row.name()).isNotBlank().hasSizeLessThanOrEqualTo(100);
        });
        assertThat(countries.stream().map(LocationSeeder.Row::isoCode).distinct().count())
                .isEqualTo(countries.size());
    }

    @Test
    @DisplayName("every city belongs to a listed country, and no city repeats within a country")
    void citiesFileIsValid() {
        Set<String> countryCodes = new HashSet<>();
        LocationSeeder.readRows(LocationSeeder.COUNTRIES_FILE).forEach(row -> countryCodes.add(row.isoCode()));

        List<LocationSeeder.Row> cities = LocationSeeder.readRows(LocationSeeder.CITIES_FILE);

        assertThat(cities).hasSizeGreaterThan(1000);
        assertThat(cities).allSatisfy(row -> {
            assertThat(countryCodes).contains(row.isoCode());
            assertThat(row.name()).isNotBlank().hasSizeLessThanOrEqualTo(100);
        });

        Set<String> keys = new HashSet<>();
        for (LocationSeeder.Row row : cities) {
            assertThat(keys.add(LocationSeeder.cityKey(row.isoCode(), row.name())))
                    .as("duplicate city %s in %s", row.name(), row.isoCode())
                    .isTrue();
        }
    }

    @Test
    @DisplayName("city keys ignore case and accents, like the database does")
    void cityKeyIgnoresCaseAndAccents() {
        assertThat(LocationSeeder.cityKey("CO", "Bogotá")).isEqualTo(LocationSeeder.cityKey("CO", "BOGOTA"));
        assertThat(LocationSeeder.cityKey("CO", "Bogotá")).isNotEqualTo(LocationSeeder.cityKey("BR", "Bogotá"));
    }

    @Test
    @DisplayName("Canada and its big cities are in the lists")
    void containsFamiliarPlaces() {
        assertThat(LocationSeeder.readRows(LocationSeeder.COUNTRIES_FILE))
                .anyMatch(row -> row.isoCode().equals("CA") && row.name().equals("Canada"));
        assertThat(LocationSeeder.readRows(LocationSeeder.CITIES_FILE))
                .anyMatch(row -> row.isoCode().equals("CA") && row.name().equals("Toronto"))
                .anyMatch(row -> row.isoCode().equals("CA") && row.name().equals("Calgary"));
    }
}
