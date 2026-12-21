package com.onetrip.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record MediaSignResponse(
        UUID tripId,
        String objectKey,
        String method,
        String uploadUrl,
        Map<String, String> headers,
        Instant expiresAt,
        String publicUrl
) {}