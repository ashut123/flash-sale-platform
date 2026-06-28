package com.assignment.flashsale.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        String name,
        BigDecimal price,
        long availableStock,
        long reservedStock,
        LocalDateTime saleStartTime,
        LocalDateTime saleEndTime,
        Instant createdAt,
        Instant updatedAt
) {
}
