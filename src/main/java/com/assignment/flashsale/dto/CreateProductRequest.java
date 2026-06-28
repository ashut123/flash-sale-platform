package com.assignment.flashsale.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CreateProductRequest(
        @NotBlank String name,
        @NotNull @DecimalMin(value = "0.01") BigDecimal price,
        @Min(1) long stock,
        @NotNull LocalDateTime saleStartTime,
        @NotNull LocalDateTime saleEndTime
) {
}
