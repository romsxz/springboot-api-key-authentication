package com.example.apikeyauth;

import com.example.apikeyauth.dto.CreateApiKeyRequest;
import com.example.apikeyauth.dto.CreatedApiKeyResponse;
import com.example.apikeyauth.repository.ApiKeyRepository;
import com.example.apikeyauth.service.ApiKeyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "MASTER_KEY=master-secret-change-in-production")
@AutoConfigureMockMvc
@DisplayName("Integration — API Key Authentication Flow")
class ApiKeyAuthApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApiKeyService apiKeyService;

    @Autowired
    private ApiKeyRepository apiKeyRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    private static final String MASTER_KEY = "master-secret-change-in-production";

    @BeforeEach
    void cleanUp() {
        apiKeyRepository.deleteAll();
    }

    @Test
    @DisplayName("Full happy-path: create key → call protected endpoint → revoke → call fails")
    void fullHappyPath() throws Exception {
        // 1. Create a new API key
        CreateApiKeyRequest createRequest = new CreateApiKeyRequest("integration-test-svc", "IT test", null);

        String createJson = mockMvc.perform(post("/api/v1/keys")
                        .header("X-Master-Key", MASTER_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rawKey").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        CreatedApiKeyResponse created = objectMapper.readValue(createJson, CreatedApiKeyResponse.class);
        String rawKey = created.rawKey();
        String keyId = created.metadata().id();

        // 2. Call a protected endpoint with the new key
        mockMvc.perform(get("/api/v1/service/ping")
                        .header("X-API-Key", rawKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("pong"))
                .andExpect(jsonPath("$.authenticatedAs").value("integration-test-svc"));

        // 3. Revoke the key
        mockMvc.perform(patch("/api/v1/keys/" + keyId + "/revoke")
                        .header("X-Master-Key", MASTER_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));

        // 4. Revoked key must be rejected
        mockMvc.perform(get("/api/v1/service/ping")
                        .header("X-API-Key", rawKey))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_API_KEY"));
    }

    @Test
    @DisplayName("Protected endpoint without API key should return 401")
    void shouldReturn401WhenNoApiKey() throws Exception {
        mockMvc.perform(get("/api/v1/service/data"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("MISSING_API_KEY"));
    }

    @Test
    @DisplayName("Protected endpoint with invalid API key should return 401")
    void shouldReturn401ForInvalidKey() throws Exception {
        mockMvc.perform(get("/api/v1/service/data")
                        .header("X-API-Key", "svckey_totally_invalid_key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_API_KEY"));
    }

    @Test
    @DisplayName("Management endpoint with wrong master key should return 401")
    void shouldReturn401ForWrongMasterKey() throws Exception {
        mockMvc.perform(get("/api/v1/keys")
                        .header("X-Master-Key", "wrong-master"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Swagger UI should be accessible without authentication")
    void shouldServeSwaggerUi() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("OpenAPI spec should be accessible without authentication")
    void shouldServeApiDocs() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("API Key Authentication Service"));
    }
}
