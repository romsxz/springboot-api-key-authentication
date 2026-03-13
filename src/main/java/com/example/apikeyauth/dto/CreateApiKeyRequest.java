package com.example.apikeyauth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

@Schema(description = "Request payload for creating a new API key")
public record CreateApiKeyRequest(

        @NotBlank(message = "Name is required")
        @Size(min = 3, max = 100, message = "Name must be between 3 and 100 characters")
        @Schema(description = "Human-readable name for this API key", example = "payment-service")
        String name,

        @Size(max = 500, message = "Description cannot exceed 500 characters")
        @Schema(description = "Optional description of what this key is used for",
                example = "Used by the payment service to call the orders API")
        String description,

        @Schema(description = "Optional expiry timestamp (ISO-8601). Null means the key never expires.",
                example = "2027-01-01T00:00:00Z")
        Instant expiresAt
) {}
