package com.assignment.flashsale.event;

import com.assignment.flashsale.domain.ForcedPaymentStatus;
import com.assignment.flashsale.domain.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;

public record PaymentRequestedEvent(
        String eventId,
        String paymentId,
        String orderId,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        ForcedPaymentStatus forceStatus,
        Instant occurredAt
) {
}
