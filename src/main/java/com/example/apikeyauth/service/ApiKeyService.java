package com.example.apikeyauth.service;

import com.example.apikeyauth.dto.ApiKeyResponse;
import com.example.apikeyauth.dto.CreateApiKeyRequest;
import com.example.apikeyauth.dto.CreatedApiKeyResponse;
import com.example.apikeyauth.model.ApiKey;

import java.util.List;

public interface ApiKeyService {

    /**
     * Generates a new API key, stores its SHA-256 hash, and returns the raw key once.
     */
    CreatedApiKeyResponse createApiKey(CreateApiKeyRequest request);

    /**
     * Validates the raw API key value. Updates lastUsedAt on success.
     * Throws {@link com.example.apikeyauth.exception.ApiKeyException} on failure.
     */
    ApiKey validateAndTouch(String rawKey);

    /**
     * Lists all API keys (metadata only — raw key is never returned after creation).
     */
    List<ApiKeyResponse> listApiKeys();

    /**
     * Revokes an API key by ID.
     */
    ApiKeyResponse revokeApiKey(String id);

    /**
     * Permanently deletes an API key by ID.
     */
    void deleteApiKey(String id);
}
