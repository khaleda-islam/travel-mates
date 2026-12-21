package com.onetrip.controller;

import com.onetrip.dto.CreateTripRequest;
import com.onetrip.dto.TripResponse;
import com.onetrip.service.TripService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping
    public ResponseEntity<TripResponse> createTrip(
        @Valid @RequestBody CreateTripRequest request,
        @AuthenticationPrincipal UUID currentUserId // Resolves the authenticated user ID from JWT
    ) {
        TripResponse response = tripService.createTrip(request, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<TripResponse>> getTrips(
        @AuthenticationPrincipal UUID currentUserId,
        @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<TripResponse> trips = tripService.getTripsForUser(currentUserId, pageable);
        return ResponseEntity.ok(trips);
    }

    @GetMapping("/{tripId}")
    public ResponseEntity<TripResponse> getTripById(
        @PathVariable UUID tripId,
        @AuthenticationPrincipal UUID currentUserId 
    ) {
        // T-006 will wire the membership authorization check here
        TripResponse trip = tripService.getTripById(tripId, currentUserId);
        return ResponseEntity.ok(trip);
    }

    /** Edits the trip's details. Only the organizer is allowed; everyone else gets 403. */
    @PutMapping("/{tripId}")
    public ResponseEntity<TripResponse> updateTrip(
        @PathVariable UUID tripId,
        @Valid @RequestBody CreateTripRequest request,
        @AuthenticationPrincipal UUID currentUserId
    ) {
        return ResponseEntity.ok(tripService.updateTrip(tripId, currentUserId, request));
    }
}