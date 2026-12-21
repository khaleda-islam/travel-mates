package com.onetrip.service;

import com.onetrip.dto.CreateTripRequest;
import com.onetrip.dto.TripResponse;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.AuthorizedMember;
import com.onetrip.security.MembershipAuthorization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

/** Creating, listing, opening and editing trips. */
@Service
public class TripService {

    private final TripRepository tripRepository;
    private final MembershipRepository membershipRepository;
    private final MembershipAuthorization membershipAuthorization;
    private final LocationService locationService;

    public TripService(TripRepository tripRepository,
                       MembershipRepository membershipRepository,
                       MembershipAuthorization membershipAuthorization,
                       LocationService locationService) {
        this.tripRepository = tripRepository;
        this.membershipRepository = membershipRepository;
        this.membershipAuthorization = membershipAuthorization;
        this.locationService = locationService;
    }

    @Transactional
    public TripResponse createTrip(CreateTripRequest request, UUID creatorUserId) {
        LocationService.Selection location = locationService.resolve(request.countryId(), request.cityId());
        TripEntity trip = new TripEntity(
            request.name(),
            location.country(),
            location.city(),
            request.startDate(),
            request.endDate()
        );
        TripEntity savedTrip = tripRepository.save(trip);

        // Invariant: The creator automatically becomes the ORGANIZER member of the trip
        MembershipEntity organizerMembership = new MembershipEntity(
            savedTrip.getId(),
            creatorUserId,
            MembershipRole.ORGANIZER,
            MembershipStatus.ACTIVE
        );
        membershipRepository.save(organizerMembership);

        return TripResponse.fromEntity(savedTrip, MembershipRole.ORGANIZER.name());
    }

    @Transactional(readOnly = true)
    public Page<TripResponse> getTripsForUser(UUID userId, Pageable pageable) {
        return tripRepository.findActiveTripsByUserId(userId, pageable)
            .map(TripResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public TripResponse getTripById(UUID tripId, UUID userId) {
        AuthorizedMember member = membershipAuthorization.requireActiveMember(userId, tripId);

        TripEntity trip = tripRepository.findById(Objects.requireNonNull(tripId))
            .orElseThrow(() -> new IllegalArgumentException("Trip not found"));
        return TripResponse.fromEntity(trip, member.role().name());
    }

    /**
     * Saves new details for a trip. Only the organizer may do this.
     *
     * @throws com.onetrip.exception.AccessDeniedException if the caller is not an active organizer
     * @throws TripNotFoundException                         if the trip no longer exists
     * @throws com.onetrip.exception.InvalidLocationException if the country or city is not in the lists
     */
    @Transactional
    public TripResponse updateTrip(UUID tripId, UUID userId, CreateTripRequest request) {
        AuthorizedMember organizer = membershipAuthorization.requireOrganizer(userId, tripId);

        TripEntity trip = tripRepository.findById(Objects.requireNonNull(tripId))
            .orElseThrow(TripNotFoundException::new);
        LocationService.Selection location = locationService.resolve(request.countryId(), request.cityId());

        trip.updateDetails(
            request.name(),
            location.country(),
            location.city(),
            request.startDate(),
            request.endDate()
        );
        return TripResponse.fromEntity(tripRepository.save(trip), organizer.role().name());
    }
}
