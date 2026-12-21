package com.onetrip.service;

import com.onetrip.dto.CityResponse;
import com.onetrip.dto.CountryResponse;
import com.onetrip.exception.InvalidLocationException;
import com.onetrip.exception.LocationNotFoundException;
import com.onetrip.model.City;
import com.onetrip.model.Country;
import com.onetrip.repository.CityRepository;
import com.onetrip.repository.CountryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Lists the standard countries and cities and checks a trip's choice against them. */
@Service
@Transactional(readOnly = true)
public class LocationService {

    /** The country and city a trip points at. Either may be null; a city always comes with its country. */
    public record Selection(Country country, City city) {
        public static Selection none() {
            return new Selection(null, null);
        }
    }

    private final CountryRepository countryRepository;
    private final CityRepository cityRepository;

    public LocationService(CountryRepository countryRepository, CityRepository cityRepository) {
        this.countryRepository = countryRepository;
        this.cityRepository = cityRepository;
    }

    public List<CountryResponse> listCountries() {
        return countryRepository.findAllByOrderByNameAsc().stream()
                .map(CountryResponse::fromEntity)
                .toList();
    }

    /**
     * @throws LocationNotFoundException if the country is not in the list
     */
    public List<CityResponse> listCities(Long countryId) {
        if (countryId == null || !countryRepository.existsById(countryId)) {
            throw new LocationNotFoundException();
        }
        return cityRepository.findAllByCountryIdOrderByNameAsc(countryId).stream()
                .map(CityResponse::fromEntity)
                .toList();
    }

    /**
     * Turns the ids sent with a trip into the matching rows. Nothing chosen is allowed; a city
     * without a country, an unknown id, or a city from another country is rejected.
     *
     * @throws InvalidLocationException if the choice is not in the standard list
     */
    public Selection resolve(Long countryId, Long cityId) {
        if (countryId == null && cityId == null) {
            return Selection.none();
        }
        if (countryId == null) {
            throw new InvalidLocationException("Choose a country before choosing a city.");
        }
        Country country = countryRepository.findById(countryId)
                .orElseThrow(() -> new InvalidLocationException("Choose a country from the list."));
        if (cityId == null) {
            return new Selection(country, null);
        }
        City city = cityRepository.findById(cityId)
                .orElseThrow(() -> new InvalidLocationException("Choose a city from the list."));
        if (!country.getId().equals(city.getCountry().getId())) {
            throw new InvalidLocationException("That city isn't in the country you chose.");
        }
        return new Selection(country, city);
    }
}
