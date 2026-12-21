package com.onetrip.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CreateTripRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private Set<ConstraintViolation<CreateTripRequest>> validate(LocalDate start, LocalDate end) {
        return validator.validate(new CreateTripRequest("Cabin weekend", null, null, start, end));
    }

    @Test
    void acceptsTripWithoutDates() {
        assertThat(validate(null, null)).isEmpty();
    }

    @Test
    void acceptsStartDateOnly() {
        assertThat(validate(LocalDate.of(2026, 8, 2), null)).isEmpty();
    }

    @Test
    void acceptsSameDayTrip() {
        LocalDate day = LocalDate.of(2026, 8, 2);
        assertThat(validate(day, day)).isEmpty();
    }

    @Test
    void acceptsEndAfterStart() {
        assertThat(validate(LocalDate.of(2026, 8, 2), LocalDate.of(2026, 8, 4))).isEmpty();
    }

    @Test
    void rejectsEndBeforeStart() {
        Set<ConstraintViolation<CreateTripRequest>> violations =
            validate(LocalDate.of(2026, 8, 4), LocalDate.of(2026, 8, 2));

        assertThat(violations)
            .singleElement()
            .satisfies(v -> {
                assertThat(v.getPropertyPath().toString()).isEqualTo("dateRangeValid");
                assertThat(v.getMessage()).isEqualTo("The end date can't be before the start date");
            });
    }

    @Test
    void rejectsEndDateWithoutStartDate() {
        Set<ConstraintViolation<CreateTripRequest>> violations = validate(null, LocalDate.of(2026, 8, 4));

        assertThat(violations)
            .singleElement()
            .satisfies(v -> {
                assertThat(v.getPropertyPath().toString()).isEqualTo("startDateSetWhenEndDateIs");
                assertThat(v.getMessage()).isEqualTo("Add a start date too, or clear the end date");
            });
    }

    @Test
    void acceptsCountryAloneOrCountryWithCity() {
        assertThat(validator.validate(new CreateTripRequest("Lisbon", 10L, null, null, null))).isEmpty();
        assertThat(validator.validate(new CreateTripRequest("Lisbon", 10L, 20L, null, null))).isEmpty();
    }

    @Test
    void rejectsCityWithoutCountry() {
        Set<ConstraintViolation<CreateTripRequest>> violations =
            validator.validate(new CreateTripRequest("Lisbon", null, 20L, null, null));

        assertThat(violations)
            .singleElement()
            .satisfies(v -> {
                assertThat(v.getPropertyPath().toString()).isEqualTo("countrySetWhenCityIs");
                assertThat(v.getMessage()).isEqualTo("Choose a country before choosing a city");
            });
    }
}
