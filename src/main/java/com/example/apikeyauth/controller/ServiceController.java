package com.example.apikeyauth.controller;

import com.example.apikeyauth.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/service")
@Tag(name = "Protected Service", description = "Example endpoints that require a valid API key.")
@SecurityRequirement(name = "ApiKeyAuth")
public class ServiceController {

    @GetMapping("/ping")
    @Operation(
            summary = "Health ping (protected)",
            description = "Returns a simple pong response. Requires a valid API key in the X-API-Key header."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pong"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Map<String, Object>> ping(Authentication authentication) {
        return ResponseEntity.ok(Map.of(
                "message", "pong",
                "authenticatedAs", authentication.getName(),
                "timestamp", Instant.now().toString()
        ));
    }

    @GetMapping("/data")
    @Operation(
            summary = "Fetch protected data",
            description = "Returns simulated internal service data. Requires a valid API key."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Data returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Map<String, Object>> getData(Authentication authentication) {
        return ResponseEntity.ok(Map.of(
                "service", "order-service",
                "calledBy", authentication.getName(),
                "records", 42,
                "timestamp", Instant.now().toString()
        ));
    }
}
