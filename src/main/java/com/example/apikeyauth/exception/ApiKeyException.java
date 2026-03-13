package com.example.apikeyauth.exception;

import org.springframework.http.HttpStatus;

public class ApiKeyException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;

    public ApiKeyException(String message, HttpStatus httpStatus, String errorCode) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public static ApiKeyException invalidKey() {
        return new ApiKeyException(
                "The provided API key is invalid or has been revoked.",
                HttpStatus.UNAUTHORIZED,
                "INVALID_API_KEY"
        );
    }

    public static ApiKeyException expiredKey() {
        return new ApiKeyException(
                "The provided API key has expired.",
                HttpStatus.UNAUTHORIZED,
                "EXPIRED_API_KEY"
        );
    }

    public static ApiKeyException missingKey() {
        return new ApiKeyException(
                "Missing API key. Provide the key in the X-API-Key header.",
                HttpStatus.UNAUTHORIZED,
                "MISSING_API_KEY"
        );
    }

    public static ApiKeyException duplicateName(String name) {
        return new ApiKeyException(
                "An API key with the name '%s' already exists.".formatted(name),
                HttpStatus.CONFLICT,
                "DUPLICATE_KEY_NAME"
        );
    }

    public static ApiKeyException notFound(String id) {
        return new ApiKeyException(
                "API key with id '%s' not found.".formatted(id),
                HttpStatus.NOT_FOUND,
                "API_KEY_NOT_FOUND"
        );
    }
}
