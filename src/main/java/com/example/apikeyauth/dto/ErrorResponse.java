package com.example.apikeyauth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Standard error response body")
public record ErrorResponse(

        @Schema(description = "HTTP status code", example = "401")
        int status,

        @Schema(description = "Short error code", example = "INVALID_API_KEY")
        String error,

        @Schema(description = "Human-readable message", example = "The provided API key is invalid or has been revoked.")
        String message,

        @Schema(description = "Request path that triggered the error", example = "/api/v1/orders")
        String path,

        @Schema(description = "Timestamp of the error")
        Instant timestamp
) {
    public static ErrorResponse of(int status, String error, String message, String path) {
        return new ErrorResponse(status, error, message, path, Instant.now());
    }
}
