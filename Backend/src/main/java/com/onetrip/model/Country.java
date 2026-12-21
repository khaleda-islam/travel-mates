package com.onetrip.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * A country in the standard location list. Trips point at a country instead of storing free text,
 * so every trip spells its destination the same way. Rows are loaded at startup by
 * {@link com.onetrip.service.LocationSeeder}.
 */
@Entity
@Table(name = "countries", uniqueConstraints = @UniqueConstraint(columnNames = "iso_code"))
public class Country {

    private static final int ISO_CODE_LENGTH = 2;
    private static final int NAME_MAX = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "iso_code", nullable = false, length = ISO_CODE_LENGTH)
    private String isoCode;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    protected Country() {
        // Required by JPA
    }

    public Country(String isoCode, String name) {
        this.isoCode = isoCode;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public String getIsoCode() {
        return isoCode;
    }

    public String getName() {
        return name;
    }
}
