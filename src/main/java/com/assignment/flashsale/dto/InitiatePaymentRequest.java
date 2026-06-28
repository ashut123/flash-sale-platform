package com.assignment.flashsale.dto;

import com.assignment.flashsale.domain.ForcedPaymentStatus;
import com.assignment.flashsale.domain.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record InitiatePaymentRequest(
        @NotBlank String orderId,
        @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
        @NotNull PaymentMethod paymentMethod,
        ForcedPaymentStatus forceStatus
) {
}
