package com.onetrip.service;

import com.onetrip.dto.CreateTripRequest;
import com.onetrip.dto.TripResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.InvalidLocationException;
import com.onetrip.model.City;
import com.onetrip.model.Country;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.AuthorizedMember;
import com.onetrip.security.MembershipAuthorization;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings ("null")
@ExtendWith(MockitoExtension.class)
class TripServiceTest {

    @Mock
    private TripRepository tripRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private MembershipAuthorization membershipAuthorization;

    @Mock
    private LocationService locationService;

    @InjectMocks
    private TripService tripService;

    private static Country country(long id, String name) {
        Country country = new Country("CA", name);
        ReflectionTestUtils.setField(country, "id", id);
        return country;
    }

    private static City city(long id, Country country, String name) {
        City city = new City(country, name);
        ReflectionTestUtils.setField(city, "id", id);
        return city;
    }

    private static AuthorizedMember member(UUID tripId, UUID userId, MembershipRole role) {
        return new AuthorizedMember(UUID.randomUUID(), tripId, userId, role);
    }

    @Test
    @DisplayName("createTrip must persist Trip and assign creator as active ORGANIZER")
    void createTrip_AssignsCreatorAsActiveOrganizer() {
        UUID creatorId = UUID.randomUUID();
        UUID generatedTripId = UUID.randomUUID();
        Country canada = country(1L, "Canada");
        City montreal = city(2L, canada, "Montreal");

        CreateTripRequest request = new CreateTripRequest(
            "Montreal Weekend",
            1L,
            2L,
            LocalDate.of(2026, 9, 1),
            LocalDate.of(2026, 9, 4)
        );
        when(locationService.resolve(1L, 2L)).thenReturn(new LocationService.Selection(canada, montreal));

        TripEntity mockSavedTrip = new TripEntity(
            request.name(),
            canada,
            montreal,
            request.startDate(),
            request.endDate()
        );
        mockSavedTrip.setId(generatedTripId);

        when(tripRepository.save(any(TripEntity.class))).thenReturn(mockSavedTrip);

        TripResponse response = tripService.createTrip(request, creatorId);

        assertThat(response.id()).isEqualTo(generatedTripId);
        assertThat(response.name()).isEqualTo("Montreal Weekend");
        assertThat(response.destination()).isEqualTo("Montreal, Canada");
        assertThat(response.countryId()).isEqualTo(1L);
        assertThat(response.cityId()).isEqualTo(2L);
        assertThat(response.role()).isEqualTo("ORGANIZER");

        // Verify membership invariant: creator must be ORGANIZER and ACTIVE
        ArgumentCaptor<MembershipEntity> membershipCaptor = ArgumentCaptor.forClass(MembershipEntity.class);
        verify(membershipRepository).save(membershipCaptor.capture());

        MembershipEntity savedMembership = membershipCaptor.getValue();
        assertThat(savedMembership.getTripId()).isEqualTo(generatedTripId);
        assertThat(savedMembership.getUserId()).isEqualTo(creatorId);
        assertThat(savedMembership.getRole()).isEqualTo(MembershipRole.ORGANIZER);
        assertThat(savedMembership.getStatus()).isEqualTo(MembershipStatus.ACTIVE);
    }

    @Test
    @DisplayName("createTrip with no destination chosen still works")
    void createTrip_NoDestination() {
        UUID creatorId = UUID.randomUUID();
        CreateTripRequest request = new CreateTripRequest("Cabin", null, null, null, null);
        when(locationService.resolve(null, null)).thenReturn(LocationService.Selection.none());

        TripEntity saved = new TripEntity("Cabin", null, null, null, null);
        saved.setId(UUID.randomUUID());
        when(tripRepository.save(any(TripEntity.class))).thenReturn(saved);

        TripResponse response = tripService.createTrip(request, creatorId);

        assertThat(response.destination()).isNull();
        assertThat(response.countryId()).isNull();
        assertThat(response.cityId()).isNull();
    }

    @Test
    @DisplayName("createTrip refuses a country or city that is not in the lists")
    void createTrip_InvalidLocation() {
        CreateTripRequest request = new CreateTripRequest("Cabin", 999L, null, null, null);
        when(locationService.resolve(999L, null))
            .thenThrow(new InvalidLocationException("Choose a country from the list."));

        assertThrows(InvalidLocationException.class, () -> tripService.createTrip(request, UUID.randomUUID()));

        verify(tripRepository, never()).save(any(TripEntity.class));
        verify(membershipRepository, never()).save(any(MembershipEntity.class));
    }

    @Test
    @DisplayName("getTripById calls requireActiveMember and returns trip and the caller's role on success")
    void getTripById_EnforcesMembershipGuard() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TripEntity trip = new TripEntity("Algonquin", "Ontario", LocalDate.now(), LocalDate.now().plusDays(2));
        trip.setId(tripId);

        when(membershipAuthorization.requireActiveMember(userId, tripId))
            .thenReturn(member(tripId, userId, MembershipRole.MEMBER));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));

        TripResponse response = tripService.getTripById(tripId, userId);

        assertThat(response.id()).isEqualTo(tripId);
        assertThat(response.destination()).isEqualTo("Ontario");
        assertThat(response.role()).isEqualTo("MEMBER");
        verify(membershipAuthorization).requireActiveMember(userId, tripId);
    }

    @Test
    @DisplayName("updateTrip lets the organizer change the name, destination and dates")
    void updateTrip_Organizer_SavesNewDetails() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Country portugal = country(5L, "Portugal");
        City lisbon = city(6L, portugal, "Lisbon");
        TripEntity trip = new TripEntity("Old name", "Somewhere old", LocalDate.of(2026, 1, 1), null);
        trip.setId(tripId);

        CreateTripRequest request = new CreateTripRequest(
            "Lisbon Trip", 5L, 6L, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 8));
        when(membershipAuthorization.requireOrganizer(userId, tripId))
            .thenReturn(member(tripId, userId, MembershipRole.ORGANIZER));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(locationService.resolve(5L, 6L)).thenReturn(new LocationService.Selection(portugal, lisbon));
        when(tripRepository.save(trip)).thenReturn(trip);

        TripResponse response = tripService.updateTrip(tripId, userId, request);

        assertThat(response.name()).isEqualTo("Lisbon Trip");
        assertThat(response.destination()).isEqualTo("Lisbon, Portugal");
        assertThat(response.startDate()).isEqualTo(LocalDate.of(2026, 5, 1));
        assertThat(response.endDate()).isEqualTo(LocalDate.of(2026, 5, 8));
        assertThat(response.role()).isEqualTo("ORGANIZER");
        verify(tripRepository).save(trip);
    }

    @Test
    @DisplayName("updateTrip keeps the old free-text destination when no country is chosen")
    void updateTrip_NoCountry_KeepsLegacyDestination() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TripEntity trip = new TripEntity("Cabin", "Muskoka", null, null);
        trip.setId(tripId);

        CreateTripRequest request = new CreateTripRequest("Cabin renamed", null, null, null, null);
        when(membershipAuthorization.requireOrganizer(userId, tripId))
            .thenReturn(member(tripId, userId, MembershipRole.ORGANIZER));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(locationService.resolve(null, null)).thenReturn(LocationService.Selection.none());
        when(tripRepository.save(trip)).thenReturn(trip);

        TripResponse response = tripService.updateTrip(tripId, userId, request);

        assertThat(response.name()).isEqualTo("Cabin renamed");
        assertThat(response.destination()).isEqualTo("Muskoka");
    }

    @Test
    @DisplayName("updateTrip is refused for anyone who is not the organizer")
    void updateTrip_NotOrganizer_Denied() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(membershipAuthorization.requireOrganizer(userId, tripId))
            .thenThrow(new AccessDeniedException("Organizer privilege is required to perform this action"));

        CreateTripRequest request = new CreateTripRequest("New name", null, null, null, null);

        assertThrows(AccessDeniedException.class, () -> tripService.updateTrip(tripId, userId, request));

        verify(tripRepository, never()).save(any(TripEntity.class));
    }
}
