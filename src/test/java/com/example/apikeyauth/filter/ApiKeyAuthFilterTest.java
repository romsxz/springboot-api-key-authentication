package com.example.apikeyauth.filter;

import com.example.apikeyauth.exception.ApiKeyException;
import com.example.apikeyauth.model.ApiKey;
import com.example.apikeyauth.model.ApiKeyStatus;
import com.example.apikeyauth.service.ApiKeyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ApiKeyAuthFilter")
class ApiKeyAuthFilterTest {

    @Mock
    private ApiKeyService apiKeyService;

    @Mock
    private FilterChain filterChain;

    private ApiKeyAuthFilter filter;

    private static final String HEADER_NAME = "X-API-Key";

    @BeforeEach
    void setUp() {
        filter = new ApiKeyAuthFilter(apiKeyService, HEADER_NAME);
        SecurityContextHolder.clearContext();
    }

    private ApiKey buildActiveKey(String name) {
        return ApiKey.builder()
                .id("id-001")
                .name(name)
                .keyHash("hash")
                .keyPrefix("svckey_")
                .status(ApiKeyStatus.ACTIVE)
                .createdAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("should authenticate and continue filter chain when API key is valid")
    void shouldAuthenticateValidKey() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER_NAME, "svckey_validkey");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(apiKeyService.validateAndTouch("svckey_validkey"))
                .thenReturn(buildActiveKey("order-service"));

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("order-service");
    }

    @Test
    @DisplayName("should return 401 when X-API-Key header is missing")
    void shouldReturn401WhenHeaderMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(filterChain, never()).doFilter(any(HttpServletRequest.class), any(HttpServletResponse.class));
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("should return 401 and not set auth context when key is invalid")
    void shouldReturn401WhenKeyInvalid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER_NAME, "svckey_badkey");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(apiKeyService.validateAndTouch("svckey_badkey"))
                .thenThrow(ApiKeyException.invalidKey());

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(filterChain, never()).doFilter(any(), any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("should return 401 when key is expired")
    void shouldReturn401WhenKeyExpired() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER_NAME, "svckey_expiredkey");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(apiKeyService.validateAndTouch("svckey_expiredkey"))
                .thenThrow(ApiKeyException.expiredKey());

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("EXPIRED_API_KEY");
    }

    @Test
    @DisplayName("should write JSON error body on 401")
    void shouldWriteJsonErrorBody() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/service/data");
        request.addHeader(HEADER_NAME, "svckey_badkey");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(apiKeyService.validateAndTouch(anyString()))
                .thenThrow(ApiKeyException.invalidKey());

        filter.doFilterInternal(request, response, filterChain);

        String body = response.getContentAsString();
        assertThat(response.getContentType()).contains("application/json");
        assertThat(body).contains("INVALID_API_KEY");
        assertThat(body).contains("401");
    }
}
