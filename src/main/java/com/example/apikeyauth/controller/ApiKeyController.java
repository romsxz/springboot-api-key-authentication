package com.example.apikeyauth.controller;

import com.example.apikeyauth.config.AppProperties;
import com.example.apikeyauth.dto.ApiKeyResponse;
import com.example.apikeyauth.dto.CreateApiKeyRequest;
import com.example.apikeyauth.dto.CreatedApiKeyResponse;
import com.example.apikeyauth.dto.ErrorResponse;
import com.example.apikeyauth.service.ApiKeyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/keys")
@RequiredArgsConstructor
@Tag(name = "Management", description = "Create, list, revoke, and delete API keys. Requires the X-Master-Key header.")
@SecurityRequirement(name = "MasterKeyAuth")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;
    private final AppProperties appProperties;

    @PostMapping
    @Operation(
            summary = "Create a new API key",
            description = "Generates a new API key. The raw key value is returned **only once** — store it securely."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "API key created successfully"),
            @ApiResponse(responseCode = "401", description = "Invalid master key",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Key name already exists",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<CreatedApiKeyResponse> createApiKey(
            @RequestHeader("X-Master-Key") String masterKey,
            @Valid @RequestBody CreateApiKeyRequest request) {

        validateMasterKey(masterKey);
        CreatedApiKeyResponse response = apiKeyService.createApiKey(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "List all API keys", description = "Returns metadata for all API keys. Raw key values are never returned.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "401", description = "Invalid master key",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<List<ApiKeyResponse>> listApiKeys(
            @RequestHeader("X-Master-Key") String masterKey) {

        validateMasterKey(masterKey);
        return ResponseEntity.ok(apiKeyService.listApiKeys());
    }

    @PatchMapping("/{id}/revoke")
    @Operation(summary = "Revoke an API key", description = "Marks the key as REVOKED. Revoked keys are immediately rejected by the auth filter.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Key revoked"),
            @ApiResponse(responseCode = "401", description = "Invalid master key",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Key not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<ApiKeyResponse> revokeApiKey(
            @RequestHeader("X-Master-Key") String masterKey,
            @PathVariable String id) {

        validateMasterKey(masterKey);
        return ResponseEntity.ok(apiKeyService.revokeApiKey(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an API key", description = "Permanently removes the API key record.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Deleted"),
            @ApiResponse(responseCode = "401", description = "Invalid master key",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Key not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> deleteApiKey(
            @RequestHeader("X-Master-Key") String masterKey,
            @PathVariable String id) {

        validateMasterKey(masterKey);
        apiKeyService.deleteApiKey(id);
        return ResponseEntity.noContent().build();
    }

    private void validateMasterKey(String providedKey) {
        if (!appProperties.masterKey().equals(providedKey)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid master key.");
        }
    }
}
