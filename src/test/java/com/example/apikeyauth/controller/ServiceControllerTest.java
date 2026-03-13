package com.example.apikeyauth.controller;

import com.example.apikeyauth.service.ApiKeyService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ServiceController.class)
@DisplayName("ServiceController")
class ServiceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ApiKeyService apiKeyService;

    @Test
    @WithMockUser(username = "order-service", roles = "SERVICE")
    @DisplayName("GET /api/v1/service/ping should return pong with authenticated name")
    void shouldReturnPong() throws Exception {
        mockMvc.perform(get("/api/v1/service/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("pong"))
                .andExpect(jsonPath("$.authenticatedAs").value("order-service"));
    }

    @Test
    @WithMockUser(username = "order-service", roles = "SERVICE")
    @DisplayName("GET /api/v1/service/data should return protected data")
    void shouldReturnData() throws Exception {
        mockMvc.perform(get("/api/v1/service/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("order-service"))
                .andExpect(jsonPath("$.calledBy").value("order-service"))
                .andExpect(jsonPath("$.records").value(42));
    }

    @Test
    @DisplayName("GET /api/v1/service/ping without auth should return 401")
    void shouldReturn401WhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/service/ping"))
                .andExpect(status().isUnauthorized());
    }
}
