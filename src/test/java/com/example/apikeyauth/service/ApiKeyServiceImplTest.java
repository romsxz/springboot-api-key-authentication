package com.example.apikeyauth.service;

import com.example.apikeyauth.dto.ApiKeyResponse;
import com.example.apikeyauth.dto.CreateApiKeyRequest;
import com.example.apikeyauth.dto.CreatedApiKeyResponse;
import com.example.apikeyauth.exception.ApiKeyException;
import com.example.apikeyauth.model.ApiKey;
import com.example.apikeyauth.model.ApiKeyStatus;
import com.example.apikeyauth.repository.ApiKeyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ApiKeyServiceImpl")
class ApiKeyServiceImplTest {

    @Mock
    private ApiKeyRepository apiKeyRepository;

    @InjectMocks
    private ApiKeyServiceImpl apiKeyService;

    private ApiKey activeApiKey;

    @BeforeEach
    void setUp() {
        activeApiKey = ApiKey.builder()
                .id("test-id-001")
                .name("payment-service")
                .keyHash("dummy-hash")
                .keyPrefix("svckey_")
                .status(ApiKeyStatus.ACTIVE)
                .createdAt(Instant.now())
                .build();
    }

    @Nested
    @DisplayName("createApiKey()")
    class CreateApiKey {

        @Test
        @DisplayName("should create and return a new key with a raw value shown once")
        void shouldCreateNewKey() {
            when(apiKeyRepository.existsByName("payment-service")).thenReturn(false);
            when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> inv.getArgument(0));

            CreateApiKeyRequest request = new CreateApiKeyRequest("payment-service", "Pays stuff", null);
            CreatedApiKeyResponse response = apiKeyService.createApiKey(request);

            assertThat(response.rawKey()).isNotBlank();
            assertThat(response.rawKey()).startsWith("svckey_");
            assertThat(response.metadata().name()).isEqualTo("payment-service");
            assertThat(response.metadata().status()).isEqualTo(ApiKeyStatus.ACTIVE);

            ArgumentCaptor<ApiKey> captor = ArgumentCaptor.forClass(ApiKey.class);
            verify(apiKeyRepository).save(captor.capture());
            ApiKey saved = captor.getValue();
            assertThat(saved.getKeyHash()).isNotBlank();
            assertThat(saved.getKeyHash()).isNotEqualTo(response.rawKey());
        }

        @Test
        @DisplayName("should throw CONFLICT when key name already exists")
        void shouldThrowOnDuplicateName() {
            when(apiKeyRepository.existsByName("payment-service")).thenReturn(true);

            CreateApiKeyRequest request = new CreateApiKeyRequest("payment-service", null, null);

            assertThatThrownBy(() -> apiKeyService.createApiKey(request))
                    .isInstanceOf(ApiKeyException.class)
                    .satisfies(ex -> {
                        ApiKeyException ake = (ApiKeyException) ex;
                        assertThat(ake.getErrorCode()).isEqualTo("DUPLICATE_KEY_NAME");
                    });

            verify(apiKeyRepository, never()).save(any());
        }

        @Test
        @DisplayName("should persist expiry date when provided")
        void shouldPersistExpiresAt() {
            Instant expiry = Instant.now().plusSeconds(3600);
            when(apiKeyRepository.existsByName(anyString())).thenReturn(false);
            when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> inv.getArgument(0));

            CreateApiKeyRequest request = new CreateApiKeyRequest("svc", null, expiry);
            apiKeyService.createApiKey(request);

            ArgumentCaptor<ApiKey> captor = ArgumentCaptor.forClass(ApiKey.class);
            verify(apiKeyRepository).save(captor.capture());
            assertThat(captor.getValue().getExpiresAt()).isEqualTo(expiry);
        }
    }

    @Nested
    @DisplayName("validateAndTouch()")
    class ValidateAndTouch {

        @Test
        @DisplayName("should return the ApiKey and update lastUsedAt for a valid key")
        void shouldValidateActiveKey() {
            String rawKey = "svckey_testkey1234567890abcdefghij";
            String hash = apiKeyService.hashKey(rawKey);
            activeApiKey.setKeyHash(hash);

            when(apiKeyRepository.findByKeyHash(hash)).thenReturn(Optional.of(activeApiKey));
            when(apiKeyRepository.save(any(ApiKey.class))).thenReturn(activeApiKey);

            ApiKey result = apiKeyService.validateAndTouch(rawKey);

            assertThat(result).isNotNull();
            assertThat(result.getName()).isEqualTo("payment-service");
            verify(apiKeyRepository).save(argThat(k -> k.getLastUsedAt() != null));
        }

        @Test
        @DisplayName("should throw UNAUTHORIZED when key hash not found")
        void shouldThrowWhenKeyNotFound() {
            when(apiKeyRepository.findByKeyHash(anyString())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> apiKeyService.validateAndTouch("svckey_unknownkey000"))
                    .isInstanceOf(ApiKeyException.class)
                    .satisfies(ex -> assertThat(((ApiKeyException) ex).getErrorCode())
                            .isEqualTo("INVALID_API_KEY"));
        }

        @Test
        @DisplayName("should throw UNAUTHORIZED when key is revoked")
        void shouldThrowWhenKeyRevoked() {
            activeApiKey.setStatus(ApiKeyStatus.REVOKED);
            String rawKey = "svckey_revokedkey000000000000000000";
            String hash = apiKeyService.hashKey(rawKey);
            activeApiKey.setKeyHash(hash);

            when(apiKeyRepository.findByKeyHash(hash)).thenReturn(Optional.of(activeApiKey));

            assertThatThrownBy(() -> apiKeyService.validateAndTouch(rawKey))
                    .isInstanceOf(ApiKeyException.class)
                    .satisfies(ex -> assertThat(((ApiKeyException) ex).getErrorCode())
                            .isEqualTo("INVALID_API_KEY"));
        }

        @Test
        @DisplayName("should throw EXPIRED when key is past its expiry")
        void shouldThrowWhenKeyExpired() {
            activeApiKey.setExpiresAt(Instant.now().minusSeconds(1));
            String rawKey = "svckey_expiredkey000000000000000000";
            String hash = apiKeyService.hashKey(rawKey);
            activeApiKey.setKeyHash(hash);

            when(apiKeyRepository.findByKeyHash(hash)).thenReturn(Optional.of(activeApiKey));

            assertThatThrownBy(() -> apiKeyService.validateAndTouch(rawKey))
                    .isInstanceOf(ApiKeyException.class)
                    .satisfies(ex -> assertThat(((ApiKeyException) ex).getErrorCode())
                            .isEqualTo("EXPIRED_API_KEY"));
        }

        @Test
        @DisplayName("should throw MISSING_API_KEY for blank input")
        void shouldThrowForBlankKey() {
            assertThatThrownBy(() -> apiKeyService.validateAndTouch("   "))
                    .isInstanceOf(ApiKeyException.class)
                    .satisfies(ex -> assertThat(((ApiKeyException) ex).getErrorCode())
                            .isEqualTo("MISSING_API_KEY"));

            assertThatThrownBy(() -> apiKeyService.validateAndTouch(null))
                    .isInstanceOf(ApiKeyException.class);
        }
    }

    @Nested
    @DisplayName("listApiKeys()")
    class ListApiKeys {

        @Test
        @DisplayName("should return mapped response list ordered by creation date")
        void shouldReturnList() {
            when(apiKeyRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(activeApiKey));

            List<ApiKeyResponse> result = apiKeyService.listApiKeys();

            assertThat(result).hasSize(1);
            assertThat(result.get(0).name()).isEqualTo("payment-service");
        }

        @Test
        @DisplayName("should return empty list when no keys exist")
        void shouldReturnEmptyList() {
            when(apiKeyRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());

            assertThat(apiKeyService.listApiKeys()).isEmpty();
        }
    }

    @Nested
    @DisplayName("revokeApiKey()")
    class RevokeApiKey {

        @Test
        @DisplayName("should set status to REVOKED")
        void shouldRevokeKey() {
            when(apiKeyRepository.findById("test-id-001")).thenReturn(Optional.of(activeApiKey));
            when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> inv.getArgument(0));

            ApiKeyResponse response = apiKeyService.revokeApiKey("test-id-001");

            assertThat(response.status()).isEqualTo(ApiKeyStatus.REVOKED);
        }

        @Test
        @DisplayName("should throw NOT_FOUND when key id does not exist")
        void shouldThrowWhenNotFound() {
            when(apiKeyRepository.findById("missing")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> apiKeyService.revokeApiKey("missing"))
                    .isInstanceOf(ApiKeyException.class)
                    .satisfies(ex -> assertThat(((ApiKeyException) ex).getErrorCode())
                            .isEqualTo("API_KEY_NOT_FOUND"));
        }
    }

    @Nested
    @DisplayName("deleteApiKey()")
    class DeleteApiKey {

        @Test
        @DisplayName("should delete key when it exists")
        void shouldDeleteKey() {
            when(apiKeyRepository.existsById("test-id-001")).thenReturn(true);

            apiKeyService.deleteApiKey("test-id-001");

            verify(apiKeyRepository).deleteById("test-id-001");
        }

        @Test
        @DisplayName("should throw NOT_FOUND when key id does not exist")
        void shouldThrowWhenNotFound() {
            when(apiKeyRepository.existsById("ghost")).thenReturn(false);

            assertThatThrownBy(() -> apiKeyService.deleteApiKey("ghost"))
                    .isInstanceOf(ApiKeyException.class)
                    .satisfies(ex -> assertThat(((ApiKeyException) ex).getErrorCode())
                            .isEqualTo("API_KEY_NOT_FOUND"));

            verify(apiKeyRepository, never()).deleteById(any());
        }
    }
}
