package com.onetrip.repository;

import com.onetrip.model.Country;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Reads the standard country list. */
@Repository
public interface CountryRepository extends JpaRepository<Country, Long> {

    /** All countries in alphabetical order, for the country dropdown. */
    List<Country> findAllByOrderByNameAsc();
}
