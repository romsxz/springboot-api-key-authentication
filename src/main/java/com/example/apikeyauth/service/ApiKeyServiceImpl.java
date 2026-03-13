package com.example.apikeyauth.service;

import com.example.apikeyauth.dto.ApiKeyResponse;
import com.example.apikeyauth.dto.CreateApiKeyRequest;
import com.example.apikeyauth.dto.CreatedApiKeyResponse;
import com.example.apikeyauth.exception.ApiKeyException;
import com.example.apikeyauth.model.ApiKey;
import com.example.apikeyauth.model.ApiKeyStatus;
import com.example.apikeyauth.repository.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyServiceImpl implements ApiKeyService {

    private static final String KEY_PREFIX_TEXT = "svckey_";
    private static final int RAW_KEY_BYTES = 32;

    private final ApiKeyRepository apiKeyRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    @Transactional
    public CreatedApiKeyResponse createApiKey(CreateApiKeyRequest request) {
        if (apiKeyRepository.existsByName(request.name())) {
            throw ApiKeyException.duplicateName(request.name());
        }

        String rawKey = generateRawKey();
        String keyHash = hashKey(rawKey);
        String keyPrefix = rawKey.substring(0, 8);

        ApiKey apiKey = ApiKey.builder()
                .name(request.name())
                .keyHash(keyHash)
                .keyPrefix(keyPrefix)
                .description(request.description())
                .expiresAt(request.expiresAt())
                .build();

        ApiKey saved = apiKeyRepository.save(apiKey);
        log.info("Created API key '{}' (id={})", saved.getName(), saved.getId());

        return new CreatedApiKeyResponse(ApiKeyResponse.from(saved), rawKey);
    }

    @Override
    @Transactional
    public ApiKey validateAndTouch(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw ApiKeyException.missingKey();
        }

        String hash = hashKey(rawKey);
        ApiKey apiKey = apiKeyRepository.findByKeyHash(hash)
                .orElseThrow(ApiKeyException::invalidKey);

        if (apiKey.getStatus() == ApiKeyStatus.REVOKED) {
            throw ApiKeyException.invalidKey();
        }

        if (apiKey.getExpiresAt() != null && Instant.now().isAfter(apiKey.getExpiresAt())) {
            throw ApiKeyException.expiredKey();
        }

        apiKey.setLastUsedAt(Instant.now());
        apiKeyRepository.save(apiKey);
        return apiKey;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApiKeyResponse> listApiKeys() {
        return apiKeyRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(ApiKeyResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public ApiKeyResponse revokeApiKey(String id) {
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> ApiKeyException.notFound(id));

        apiKey.setStatus(ApiKeyStatus.REVOKED);
        ApiKey saved = apiKeyRepository.save(apiKey);
        log.info("Revoked API key '{}' (id={})", saved.getName(), saved.getId());
        return ApiKeyResponse.from(saved);
    }

    @Override
    @Transactional
    public void deleteApiKey(String id) {
        if (!apiKeyRepository.existsById(id)) {
            throw ApiKeyException.notFound(id);
        }
        apiKeyRepository.deleteById(id);
        log.info("Deleted API key id={}", id);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String generateRawKey() {
        byte[] bytes = new byte[RAW_KEY_BYTES];
        secureRandom.nextBytes(bytes);
        return KEY_PREFIX_TEXT + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    String hashKey(String rawKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
