package com.kiran.coupon_service.repository;

import com.kiran.coupon_service.entity.RedemptionEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RedemptionEventRepository extends JpaRepository<RedemptionEvent, Long> {
    boolean existsByIdempotencyKey(String idempotencyKey);
}