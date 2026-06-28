package com.assignment.flashsale.dto;

import com.assignment.flashsale.domain.ForcedPaymentStatus;
import com.assignment.flashsale.domain.PaymentMethod;
import com.assignment.flashsale.domain.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        String paymentId,
        String orderId,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        PaymentStatus status,
        ForcedPaymentStatus forceStatus,
        String gatewayTransactionId,
        Instant createdAt,
        Instant updatedAt
) {
}
