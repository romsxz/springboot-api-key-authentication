package com.example.apikeyauth.controller;

import com.example.apikeyauth.config.AppProperties;
import com.example.apikeyauth.dto.ApiKeyResponse;
import com.example.apikeyauth.dto.CreateApiKeyRequest;
import com.example.apikeyauth.dto.CreatedApiKeyResponse;
import com.example.apikeyauth.exception.ApiKeyException;
import com.example.apikeyauth.model.ApiKeyStatus;
import com.example.apikeyauth.service.ApiKeyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ApiKeyController.class)
@DisplayName("ApiKeyController")
class ApiKeyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ApiKeyService apiKeyService;

    @MockBean
    private AppProperties appProperties;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    private static final String VALID_MASTER_KEY = "master-secret";
    private static final String BASE_URL = "/api/v1/keys";

    private ApiKeyResponse buildMetadata(String id, String name, ApiKeyStatus status) {
        return new ApiKeyResponse(id, name, "svckey_*******", status,
                Instant.now(), null, null, "Test key");
    }

    @Nested
    @DisplayName("POST /api/v1/keys")
    class CreateKey {

        @Test
        @WithMockUser
        @DisplayName("should return 201 with raw key when master key is valid")
        void shouldCreateKey() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);

            ApiKeyResponse meta = buildMetadata("id-1", "payment-svc", ApiKeyStatus.ACTIVE);
            CreatedApiKeyResponse responseDto = new CreatedApiKeyResponse(meta, "svckey_rawkeyvalue");

            when(apiKeyService.createApiKey(any(CreateApiKeyRequest.class))).thenReturn(responseDto);

            CreateApiKeyRequest body = new CreateApiKeyRequest("payment-svc", "desc", null);

            mockMvc.perform(post(BASE_URL)
                            .with(csrf())
                            .header("X-Master-Key", VALID_MASTER_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.rawKey").value("svckey_rawkeyvalue"))
                    .andExpect(jsonPath("$.metadata.name").value("payment-svc"));
        }

        @Test
        @WithMockUser
        @DisplayName("should return 401 when master key is wrong")
        void shouldReturn401ForWrongMasterKey() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);

            CreateApiKeyRequest body = new CreateApiKeyRequest("svc", null, null);

            mockMvc.perform(post(BASE_URL)
                            .with(csrf())
                            .header("X-Master-Key", "wrong-key")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser
        @DisplayName("should return 400 when request body is invalid")
        void shouldReturn400ForInvalidBody() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);

            String badBody = "{\"name\": \"\"}";

            mockMvc.perform(post(BASE_URL)
                            .with(csrf())
                            .header("X-Master-Key", VALID_MASTER_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badBody))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser
        @DisplayName("should return 409 when key name already exists")
        void shouldReturn409OnDuplicateName() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);
            when(apiKeyService.createApiKey(any())).thenThrow(ApiKeyException.duplicateName("dup-svc"));

            CreateApiKeyRequest body = new CreateApiKeyRequest("dup-svc", null, null);

            mockMvc.perform(post(BASE_URL)
                            .with(csrf())
                            .header("X-Master-Key", VALID_MASTER_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("DUPLICATE_KEY_NAME"));
        }
    }

    @Nested
    @DisplayName("GET /api/v1/keys")
    class ListKeys {

        @Test
        @WithMockUser
        @DisplayName("should return list of all keys")
        void shouldReturnList() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);
            when(apiKeyService.listApiKeys()).thenReturn(List.of(
                    buildMetadata("id-1", "svc-a", ApiKeyStatus.ACTIVE),
                    buildMetadata("id-2", "svc-b", ApiKeyStatus.REVOKED)
            ));

            mockMvc.perform(get(BASE_URL)
                            .header("X-Master-Key", VALID_MASTER_KEY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2));
        }
    }

    @Nested
    @DisplayName("PATCH /api/v1/keys/{id}/revoke")
    class RevokeKey {

        @Test
        @WithMockUser
        @DisplayName("should return 200 with updated metadata after revoke")
        void shouldRevokeKey() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);
            when(apiKeyService.revokeApiKey("id-1"))
                    .thenReturn(buildMetadata("id-1", "payment-svc", ApiKeyStatus.REVOKED));

            mockMvc.perform(patch(BASE_URL + "/id-1/revoke")
                            .with(csrf())
                            .header("X-Master-Key", VALID_MASTER_KEY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("REVOKED"));
        }

        @Test
        @WithMockUser
        @DisplayName("should return 404 when key id does not exist")
        void shouldReturn404() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);
            when(apiKeyService.revokeApiKey("ghost")).thenThrow(ApiKeyException.notFound("ghost"));

            mockMvc.perform(patch(BASE_URL + "/ghost/revoke")
                            .with(csrf())
                            .header("X-Master-Key", VALID_MASTER_KEY))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("API_KEY_NOT_FOUND"));
        }
    }

    @Nested
    @DisplayName("DELETE /api/v1/keys/{id}")
    class DeleteKey {

        @Test
        @WithMockUser
        @DisplayName("should return 204 on successful delete")
        void shouldDeleteKey() throws Exception {
            when(appProperties.masterKey()).thenReturn(VALID_MASTER_KEY);
            doNothing().when(apiKeyService).deleteApiKey("id-1");

            mockMvc.perform(delete(BASE_URL + "/id-1")
                            .with(csrf())
                            .header("X-Master-Key", VALID_MASTER_KEY))
                    .andExpect(status().isNoContent());
        }
    }
}
