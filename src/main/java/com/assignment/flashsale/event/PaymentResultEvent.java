package com.assignment.flashsale.event;

import com.assignment.flashsale.domain.ForcedPaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResultEvent(
        String eventId,
        String sourceEventId,
        String paymentId,
        String orderId,
        ForcedPaymentStatus status,
        BigDecimal amount,
        Instant occurredAt
) {
}
