package com.example.service.configuration.controller_advice;

public record ApiError(
        String message,
        int status,
        String timestamp
) {
}
