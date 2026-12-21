package com.onetrip.repository;

import com.onetrip.model.City;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Reads the standard city list. */
@Repository
public interface CityRepository extends JpaRepository<City, Long> {

    /** The cities of one country in alphabetical order, for the city dropdown. */
    List<City> findAllByCountryIdOrderByNameAsc(Long countryId);
}
