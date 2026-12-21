package com.onetrip.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "trips")
public class TripEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String name;

    /** Free-text destination from before the standard country and city lists. New trips leave it empty. */
    @Size(max = 150)
    @Column(length = 150)
    private String destination;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "country_id")
    private Country country;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "city_id")
    private City city;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public TripEntity() {
    }

    public TripEntity(String name, String destination, LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.destination = destination;
        this.startDate = startDate;
        this.endDate = endDate;
        this.createdAt = Instant.now();
    }

    /** A trip whose destination comes from the standard country and city lists. */
    public TripEntity(String name, Country country, City city, LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.country = country;
        this.city = city;
        this.startDate = startDate;
        this.endDate = endDate;
        this.createdAt = Instant.now();
    }

    /**
     * Replaces the details an organizer can edit. Choosing a country also retires the old
     * free-text destination; leaving the location empty keeps whatever the trip already shows.
     */
    public void updateDetails(String name, Country country, City city, LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.country = country;
        this.city = city;
        if (country != null) {
            this.destination = null;
        }
        this.startDate = startDate;
        this.endDate = endDate;
    }

    /** The destination as people read it: "City, Country", the country alone, or the older free text. */
    public String getDestinationLabel() {
        if (city != null) {
            return city.getName() + ", " + city.getCountry().getName();
        }
        if (country != null) {
            return country.getName();
        }
        return destination;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    // Getters and Setters
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public Country getCountry() {
        return country;
    }

    public City getCity() {
        return city;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

}