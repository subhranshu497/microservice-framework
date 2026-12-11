package com.platform.orderservice.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderEventPayload(
        UUID orderId,
        String customerId,
        String sku,
        int quantity,
        BigDecimal totalAmount,
        String status,
        Instant occurredAt
) {
}
