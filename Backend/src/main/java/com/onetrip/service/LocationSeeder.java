package com.onetrip.service;

import com.onetrip.model.City;
import com.onetrip.model.Country;
import com.onetrip.repository.CityRepository;
import com.onetrip.repository.CountryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads the standard country and city lists into the database when the backend starts. It only adds
 * rows that are missing, so running it again (every restart) changes nothing. The lists live in
 * {@code locations/countries.tsv} and {@code locations/cities.tsv}; each line is an ISO country
 * code, a tab, then the name. {@code Backend/tools/generate_locations.py} rebuilds both files.
 */
@Component
@ConditionalOnProperty(name = "app.locations.seed-on-startup", havingValue = "true", matchIfMissing = true)
public class LocationSeeder implements ApplicationRunner {

    static final String COUNTRIES_FILE = "locations/countries.tsv";
    static final String CITIES_FILE = "locations/cities.tsv";

    private static final Logger log = LoggerFactory.getLogger(LocationSeeder.class);

    /** One line of a list file: the ISO code of the country and the name of the country or city. */
    record Row(String isoCode, String name) {
    }

    private final CountryRepository countryRepository;
    private final CityRepository cityRepository;
    private final TransactionTemplate transactionTemplate;

    public LocationSeeder(CountryRepository countryRepository,
                          CityRepository cityRepository,
                          PlatformTransactionManager transactionManager) {
        this.countryRepository = countryRepository;
        this.cityRepository = cityRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(ApplicationArguments args) {
        transactionTemplate.executeWithoutResult(status -> seed());
    }

    void seed() {
        Map<String, Country> countriesByIso = new HashMap<>();
        for (Country existing : countryRepository.findAll()) {
            countriesByIso.put(existing.getIsoCode(), existing);
        }

        List<Country> newCountries = new ArrayList<>();
        for (Row row : readRows(COUNTRIES_FILE)) {
            if (!countriesByIso.containsKey(row.isoCode())) {
                Country country = new Country(row.isoCode(), row.name());
                countriesByIso.put(row.isoCode(), country);
                newCountries.add(country);
            }
        }
        countryRepository.saveAll(newCountries);

        Set<String> knownCities = new HashSet<>();
        for (City existing : cityRepository.findAll()) {
            knownCities.add(cityKey(existing.getCountry().getIsoCode(), existing.getName()));
        }

        List<City> newCities = new ArrayList<>();
        for (Row row : readRows(CITIES_FILE)) {
            Country country = countriesByIso.get(row.isoCode());
            if (country != null && knownCities.add(cityKey(row.isoCode(), row.name()))) {
                newCities.add(new City(country, row.name()));
            }
        }
        cityRepository.saveAll(newCities);

        if (!newCountries.isEmpty() || !newCities.isEmpty()) {
            log.info("Loaded {} countries and {} cities into the location tables",
                    newCountries.size(), newCities.size());
        }
    }

    /**
     * Reads one list file from the classpath.
     *
     * @throws IllegalStateException if a line is not "code, tab, name"
     */
    static List<Row> readRows(String resourcePath) {
        List<Row> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource(resourcePath).getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                    throw new IllegalStateException("Bad line in " + resourcePath + ": " + line);
                }
                rows.add(new Row(parts[0].trim(), parts[1].trim()));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resourcePath, e);
        }
        return rows;
    }

    /**
     * MySQL compares city names without case or accents, so "Bogota" and "Bogotá" count as the same
     * city there. The key does the same, so a repeat can never reach the database and break startup.
     */
    static String cityKey(String isoCode, String name) {
        String plain = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return isoCode + "\t" + plain.toLowerCase(Locale.ROOT);
    }
}
