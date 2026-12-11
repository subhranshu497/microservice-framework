package com.platform.orderservice.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateOrderRequest(
        @NotBlank(message = "customerId must not be blank")
        @Size(max = 64, message = "customerId must be at most 64 characters")
        String customerId,

        @NotBlank(message = "sku must not be blank")
        @Size(max = 64, message = "sku must be at most 64 characters")
        String sku,

        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 1000, message = "quantity must be at most 1000")
        int quantity,

        @NotNull(message = "unitPrice is required")
        @DecimalMin(value = "0.01", message = "unitPrice must be greater than 0")
        BigDecimal unitPrice
) {
}
