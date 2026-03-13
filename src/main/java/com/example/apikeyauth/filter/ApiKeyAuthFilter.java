package com.example.apikeyauth.filter;

import com.example.apikeyauth.exception.ApiKeyException;
import com.example.apikeyauth.model.ApiKey;
import com.example.apikeyauth.service.ApiKeyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@RequiredArgsConstructor
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    private final ApiKeyService apiKeyService;
    private final String apiKeyHeaderName;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/h2-console")
                || path.startsWith("/api/v1/keys")
                || path.equals("/actuator/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String rawKey = request.getHeader(apiKeyHeaderName);

        if (rawKey == null || rawKey.isBlank()) {
            writeUnauthorized(response, request.getRequestURI(),
                    "MISSING_API_KEY",
                    "Missing API key. Provide the key in the " + apiKeyHeaderName + " header.");
            return;
        }

        try {
            ApiKey apiKey = apiKeyService.validateAndTouch(rawKey);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            apiKey.getName(),
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_SERVICE"))
                    );

            SecurityContextHolder.getContext().setAuthentication(authentication);
            log.debug("Authenticated API key '{}' for {}", apiKey.getName(), request.getRequestURI());
            filterChain.doFilter(request, response);

        } catch (ApiKeyException ex) {
            SecurityContextHolder.clearContext();
            writeUnauthorized(response, request.getRequestURI(),
                    ex.getErrorCode(), ex.getMessage());
        }
    }

    private void writeUnauthorized(HttpServletResponse response,
                                   String path,
                                   String errorCode,
                                   String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        Map<String, Object> body = Map.of(
                "status", 401,
                "error", errorCode,
                "message", message,
                "path", path,
                "timestamp", Instant.now().toString()
        );

        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        response.getWriter().write(mapper.writeValueAsString(body));
    }
}
