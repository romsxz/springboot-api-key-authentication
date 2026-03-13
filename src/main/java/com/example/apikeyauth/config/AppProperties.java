package com.example.apikeyauth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.api-key")
public record AppProperties(
        String headerName,
        String masterKey
) {}
