package com.onetrip.dto;

import jakarta.validation.constraints.NotBlank;

public record MediaSignRequest(
        @NotBlank String fileName,
        @NotBlank String contentType
) {}