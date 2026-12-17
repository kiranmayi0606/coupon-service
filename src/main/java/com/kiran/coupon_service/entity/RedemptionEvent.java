package com.kiran.coupon_service.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "redemption_events")
public class RedemptionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "coupon_id", nullable = false)
    private String couponId;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "redeemed_by", nullable = false)
    private String redeemedBy;

    @Column(name = "redeemed_at", nullable = false)
    private Instant redeemedAt = Instant.now();

    public RedemptionEvent() {}

    public RedemptionEvent(String couponId, String idempotencyKey, String redeemedBy) {
        this.couponId = couponId;
        this.idempotencyKey = idempotencyKey;
        this.redeemedBy = redeemedBy;
    }
}