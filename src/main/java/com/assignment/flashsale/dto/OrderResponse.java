package com.assignment.flashsale.dto;

import com.assignment.flashsale.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(
        String orderId,
        Long userId,
        Long productId,
        int quantity,
        BigDecimal amount,
        OrderStatus status,
        Instant expiresAt,
        Instant createdAt,
        Instant updatedAt
) {
}
