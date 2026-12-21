package com.onetrip.service;

import com.onetrip.dto.CityResponse;
import com.onetrip.dto.CountryResponse;
import com.onetrip.exception.InvalidLocationException;
import com.onetrip.exception.LocationNotFoundException;
import com.onetrip.model.City;
import com.onetrip.model.Country;
import com.onetrip.repository.CityRepository;
import com.onetrip.repository.CountryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LocationServiceTest {

    @Mock
    private CountryRepository countryRepository;
    @Mock
    private CityRepository cityRepository;

    private LocationService service;
    private Country canada;
    private Country portugal;
    private City calgary;
    private City lisbon;

    private static Country country(long id, String iso, String name) {
        Country country = new Country(iso, name);
        ReflectionTestUtils.setField(country, "id", id);
        return country;
    }

    private static City city(long id, Country country, String name) {
        City city = new City(country, name);
        ReflectionTestUtils.setField(city, "id", id);
        return city;
    }

    @BeforeEach
    void setUp() {
        service = new LocationService(countryRepository, cityRepository);
        canada = country(1L, "CA", "Canada");
        portugal = country(2L, "PT", "Portugal");
        calgary = city(10L, canada, "Calgary");
        lisbon = city(20L, portugal, "Lisbon");

        when(countryRepository.findById(1L)).thenReturn(Optional.of(canada));
        when(countryRepository.findById(2L)).thenReturn(Optional.of(portugal));
        when(cityRepository.findById(10L)).thenReturn(Optional.of(calgary));
        when(cityRepository.findById(20L)).thenReturn(Optional.of(lisbon));
    }

    @Test
    @DisplayName("listCountries returns every country with its id, code and name")
    void listCountries() {
        when(countryRepository.findAllByOrderByNameAsc()).thenReturn(List.of(canada, portugal));

        List<CountryResponse> result = service.listCountries();

        assertThat(result).extracting(CountryResponse::name).containsExactly("Canada", "Portugal");
        assertThat(result.get(0).id()).isEqualTo(1L);
        assertThat(result.get(0).isoCode()).isEqualTo("CA");
    }

    @Test
    @DisplayName("listCities returns the cities of one country")
    void listCities() {
        when(countryRepository.existsById(1L)).thenReturn(true);
        when(cityRepository.findAllByCountryIdOrderByNameAsc(1L)).thenReturn(List.of(calgary));

        List<CityResponse> result = service.listCities(1L);

        assertThat(result).extracting(CityResponse::name).containsExactly("Calgary");
    }

    @Test
    @DisplayName("listCities returns an empty list for a country with no cities")
    void listCities_EmptyCountry() {
        when(countryRepository.existsById(2L)).thenReturn(true);
        when(cityRepository.findAllByCountryIdOrderByNameAsc(2L)).thenReturn(List.of());

        assertThat(service.listCities(2L)).isEmpty();
    }

    @Test
    @DisplayName("listCities says not found for a country that is not in the list")
    void listCities_UnknownCountry() {
        when(countryRepository.existsById(99L)).thenReturn(false);

        assertThrows(LocationNotFoundException.class, () -> service.listCities(99L));
    }

    @Test
    @DisplayName("resolve accepts no destination, a country alone, or a country with one of its cities")
    void resolve_ValidChoices() {
        assertThat(service.resolve(null, null)).isEqualTo(LocationService.Selection.none());

        LocationService.Selection countryOnly = service.resolve(1L, null);
        assertThat(countryOnly.country()).isSameAs(canada);
        assertThat(countryOnly.city()).isNull();

        LocationService.Selection both = service.resolve(1L, 10L);
        assertThat(both.country()).isSameAs(canada);
        assertThat(both.city()).isSameAs(calgary);
    }

    @Test
    @DisplayName("resolve rejects a city without a country")
    void resolve_CityWithoutCountry() {
        InvalidLocationException error =
                assertThrows(InvalidLocationException.class, () -> service.resolve(null, 10L));

        assertThat(error.getMessage()).isEqualTo("Choose a country before choosing a city.");
    }

    @Test
    @DisplayName("resolve rejects ids that are not in the lists")
    void resolve_UnknownIds() {
        when(countryRepository.findById(99L)).thenReturn(Optional.empty());
        when(cityRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(InvalidLocationException.class, () -> service.resolve(99L, null));
        assertThrows(InvalidLocationException.class, () -> service.resolve(1L, 99L));
    }

    @Test
    @DisplayName("resolve rejects a city that is in a different country")
    void resolve_CityFromAnotherCountry() {
        InvalidLocationException error =
                assertThrows(InvalidLocationException.class, () -> service.resolve(1L, 20L));

        assertThat(error.getMessage()).isEqualTo("That city isn't in the country you chose.");
    }
}
