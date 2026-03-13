package com.example.apikeyauth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Response returned once when an API key is first created. The raw key is shown only here — store it securely.")
public record CreatedApiKeyResponse(

        @Schema(description = "API key metadata")
        ApiKeyResponse metadata,

        @Schema(description = "The raw API key value. This is shown ONLY once — copy and store it securely.",
                example = "svckey_abcd1234efgh5678ijkl9012mnop3456")
        String rawKey
) {}
