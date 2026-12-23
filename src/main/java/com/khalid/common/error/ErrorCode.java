package com.khalid.common.error;

public enum ErrorCode {
    VALIDATION_ERROR,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    BUSINESS_RULE_VIOLATION,
    IDEMPOTENCY_KEY_REUSED,
    TOO_MANY_REQUESTS,
    INTERNAL_ERROR;

    /**
     * Maps HTTP status codes to their default application error codes.
     */
    public static ErrorCode fromStatus(int status) {
        return switch (status) {
            case 400 -> VALIDATION_ERROR;
            case 401 -> UNAUTHORIZED;
            case 403 -> FORBIDDEN;
            case 404 -> NOT_FOUND;
            case 409 -> CONFLICT;
            case 422 -> BUSINESS_RULE_VIOLATION;
            case 429 -> TOO_MANY_REQUESTS;
            default -> status >= 500
                    ? INTERNAL_ERROR
                    : VALIDATION_ERROR;
        };
    }
}
