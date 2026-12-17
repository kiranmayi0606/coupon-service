package com.kiran.coupon_service.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record CreateCouponRequest(
    @NotBlank String serviceType,
    @NotBlank String discountAmount,
    @NotNull @FutureOrPresent LocalDate expirationDate,
    String recipientName,
    @Email String recipientEmail,
    @Min(1) @Max(10) Integer usesAllowed // omit or null for Unlimited
) {}