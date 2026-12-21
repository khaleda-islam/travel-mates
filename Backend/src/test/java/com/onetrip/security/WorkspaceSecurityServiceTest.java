package com.onetrip.security;

import com.onetrip.exception.AccessDeniedException;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.repository.MembershipRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkspaceSecurityServiceTest {

    @Mock
    private MembershipRepository membershipRepository;

    @InjectMocks
    private WorkspaceSecurityService workspaceSecurityService;

    @Test
    @DisplayName("requireActiveMember returns AuthorizedMember when membership is ACTIVE")
    void requireActiveMember_Success() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        MembershipEntity entity = new MembershipEntity(tripId, userId, MembershipRole.MEMBER, MembershipStatus.ACTIVE);
        entity.setId(UUID.randomUUID());

        when(membershipRepository.findByTripIdAndUserIdAndStatus(tripId, userId, MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(entity));

        AuthorizedMember result = workspaceSecurityService.requireActiveMember(userId, tripId);

        assertThat(result.membershipId()).isEqualTo(entity.getId());
        assertThat(result.tripId()).isEqualTo(tripId);
        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.role()).isEqualTo(MembershipRole.MEMBER);
        assertThat(result.isOrganizer()).isFalse();
        verify(membershipRepository).findByTripIdAndUserIdAndStatus(tripId, userId, MembershipStatus.ACTIVE);
    }

    @Test
    @DisplayName("requireActiveMember throws 403 AccessDeniedException when membership record is missing")
    void requireActiveMember_ThrowsWhenNotFound() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findByTripIdAndUserIdAndStatus(tripId, userId, MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> workspaceSecurityService.requireActiveMember(userId, tripId))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("User is not an active member of this trip workspace");
    }

    @Test
    @DisplayName("requireOrganizer returns AuthorizedMember when member has ORGANIZER role")
    void requireOrganizer_Success() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        MembershipEntity entity = new MembershipEntity(tripId, userId, MembershipRole.ORGANIZER,
                MembershipStatus.ACTIVE);
        entity.setId(UUID.randomUUID());

        when(membershipRepository.findByTripIdAndUserIdAndStatus(tripId, userId, MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(entity));

        AuthorizedMember result = workspaceSecurityService.requireOrganizer(userId, tripId);

        assertThat(result.role()).isEqualTo(MembershipRole.ORGANIZER);
        assertThat(result.isOrganizer()).isTrue();
    }

    @Test
    @DisplayName("requireOrganizer throws 403 AccessDeniedException when member has standard MEMBER role")
    void requireOrganizer_ThrowsWhenRoleIsMember() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        MembershipEntity entity = new MembershipEntity(tripId, userId, MembershipRole.MEMBER, MembershipStatus.ACTIVE);

        when(membershipRepository.findByTripIdAndUserIdAndStatus(tripId, userId, MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> workspaceSecurityService.requireOrganizer(userId, tripId))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Organizer privilege is required to perform this action");
    }
}