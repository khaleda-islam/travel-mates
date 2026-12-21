package com.onetrip.controller;

import com.onetrip.dto.MediaItemResponse;
import com.onetrip.dto.MediaSignRequest;
import com.onetrip.dto.MediaSignResponse;
import com.onetrip.security.SecurityContextHelper;
import com.onetrip.service.MediaSigningService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/media")
public class MediaController {

    private final MediaSigningService mediaSigningService;
    private final SecurityContextHelper securityContextHelper;

    public MediaController(
            MediaSigningService mediaSigningService,
            SecurityContextHelper securityContextHelper
    ) {
        this.mediaSigningService = mediaSigningService;
        this.securityContextHelper = securityContextHelper;
    }

    @PostMapping("/sign")
    public ResponseEntity<MediaSignResponse> signTripPhotoUpload(
            @PathVariable UUID tripId,
            @Valid @RequestBody MediaSignRequest request
    ) {
        UUID currentUserId = securityContextHelper.requireCurrentUserId();
        MediaSignResponse response =
                mediaSigningService.signTripPhotoUpload(tripId, currentUserId, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<MediaItemResponse>> listTripMedia(
            @PathVariable UUID tripId
    ) {
        UUID currentUserId = securityContextHelper.requireCurrentUserId();
        return ResponseEntity.ok(mediaSigningService.listTripMedia(tripId, currentUserId));
    }

    /** Deletes one photo or video. Only the person who added it may do this. */
    @DeleteMapping
    public ResponseEntity<Void> deleteTripMedia(
            @PathVariable UUID tripId,
            @RequestParam String objectKey
    ) {
        UUID currentUserId = securityContextHelper.requireCurrentUserId();
        mediaSigningService.deleteTripMedia(tripId, currentUserId, objectKey);
        return ResponseEntity.noContent().build();
    }
}
