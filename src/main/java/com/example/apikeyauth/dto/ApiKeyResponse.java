package com.example.apikeyauth.dto;

import com.example.apikeyauth.model.ApiKey;
import com.example.apikeyauth.model.ApiKeyStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "API key metadata returned by management endpoints")
public record ApiKeyResponse(

        @Schema(description = "Unique identifier of the API key record")
        String id,

        @Schema(description = "Human-readable name")
        String name,

        @Schema(description = "First 8 characters of the key — safe to display")
        String keyPrefix,

        @Schema(description = "Current status")
        ApiKeyStatus status,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "Expiry timestamp; null if the key never expires")
        Instant expiresAt,

        @Schema(description = "Timestamp of the last successful authentication")
        Instant lastUsedAt,

        @Schema(description = "Optional description")
        String description
) {
    public static ApiKeyResponse from(ApiKey apiKey) {
        return new ApiKeyResponse(
                apiKey.getId(),
                apiKey.getName(),
                apiKey.getKeyPrefix() + "********",
                apiKey.getStatus(),
                apiKey.getCreatedAt(),
                apiKey.getExpiresAt(),
                apiKey.getLastUsedAt(),
                apiKey.getDescription()
        );
    }
}
