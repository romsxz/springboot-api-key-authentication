package com.example.apikeyauth.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.security.SecuritySchemes;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "API Key Authentication Service",
                version = "1.0.0",
                description = """
                        Internal service authentication using API keys.
                        
                        ## How it works
                        1. Use the **Management** endpoints (`/api/v1/keys`) with the `X-Master-Key` header to create API keys.
                        2. Copy the `rawKey` from the creation response — it is shown **only once**.
                        3. Include the key in the `X-API-Key` header on every protected request.
                        
                        ## Authentication
                        Click **Authorize** and enter your API key in the `ApiKeyAuth` field.
                        """,
                contact = @Contact(name = "Internal Platform Team")
        ),
        servers = @Server(url = "http://localhost:8080", description = "Local development")
)
@SecuritySchemes({
        @SecurityScheme(
                name = "ApiKeyAuth",
                type = SecuritySchemeType.APIKEY,
                in = SecuritySchemeIn.HEADER,
                paramName = "X-API-Key",
                description = "API key for accessing protected service endpoints"
        ),
        @SecurityScheme(
                name = "MasterKeyAuth",
                type = SecuritySchemeType.APIKEY,
                in = SecuritySchemeIn.HEADER,
                paramName = "X-Master-Key",
                description = "Master key for managing (create/revoke/delete) API keys"
        )
})
public class OpenApiConfig {}
