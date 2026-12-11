package com.platform.framework.error;

public record ValidationErrorDetail(
        String field,
        String message,
        Object rejectedValue
) {
}
