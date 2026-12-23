package com.campusbus.common.exception;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public record ApiErrorResponse(
    Instant timestamp,
    int status,
    String error,
    String message
) {
    public static ApiErrorResponse of(int status, String error, String message) {
        return new ApiErrorResponse(
            Instant.now().truncatedTo(ChronoUnit.SECONDS),
            status,
            error,
            message
        );
    }
}