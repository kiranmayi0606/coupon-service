package com.kiran.coupon_service.dto;

import java.time.LocalDate;

public record CouponResponse(
    String id,
    String serviceType,
    String discountAmount,
    LocalDate expirationDate,
    Integer usesAllowed,
    Integer remainingUses,
    int redemptionCount,
    String status,
    String signature,
    String qrCodeUrl
) {}