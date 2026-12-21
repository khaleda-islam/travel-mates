package com.onetrip.controller;

import com.onetrip.dto.InviteLinkResponse;
import com.onetrip.service.InviteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** US-004: organizer invite-link endpoints. */
@RestController
@RequestMapping("/api/v1/trips/{tripId}/invites")
public class InviteController {

    private final InviteService inviteService;

    public InviteController(InviteService inviteService) {
        this.inviteService = inviteService;
    }

    @PostMapping
    public ResponseEntity<InviteLinkResponse> generate(
            @PathVariable UUID tripId,
            @AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("Cache-Control", "no-store")
                .body(inviteService.generate(tripId, currentUserId));
    }

    @DeleteMapping("/active")
    public ResponseEntity<Void> revokeActive(
            @PathVariable UUID tripId,
            @AuthenticationPrincipal UUID currentUserId) {
        inviteService.revokeActive(tripId, currentUserId);
        return ResponseEntity.noContent().build();
    }
}
