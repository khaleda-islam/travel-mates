package com.onetrip.dto;

import java.time.Instant;

/** One photo or video in a trip's gallery. {@code uploadedBy} is the user id of the person who added it. */
public record MediaItemResponse(
        String objectKey,
        String fileName,
        String contentType,
        long sizeBytes,
        Instant uploadedAt,
        String viewUrl,
        String downloadUrl,
        String uploadedBy
) {}
