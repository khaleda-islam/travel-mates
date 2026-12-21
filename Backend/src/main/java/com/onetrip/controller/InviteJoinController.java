package com.onetrip.controller;

import com.onetrip.dto.InvitePreviewResponse;
import com.onetrip.dto.JoinResponse;
import com.onetrip.service.InviteJoinService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** US-005: invite preview (public) and join (authenticated). */
@RestController
@RequestMapping("/api/v1/invites/{inviteToken}")
public class InviteJoinController {

    private final InviteJoinService inviteJoinService;

    public InviteJoinController(InviteJoinService inviteJoinService) {
        this.inviteJoinService = inviteJoinService;
    }

    @GetMapping
    public ResponseEntity<InvitePreviewResponse> preview(@PathVariable String inviteToken) {
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .body(inviteJoinService.preview(inviteToken));
    }

    @PostMapping("/join")
    public ResponseEntity<JoinResponse> join(
            @PathVariable String inviteToken,
            @AuthenticationPrincipal UUID currentUserId) {
        InviteJoinService.JoinResult result = inviteJoinService.join(inviteToken, currentUserId);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .header("Cache-Control", "no-store")
                .body(result.membership());
    }
}
