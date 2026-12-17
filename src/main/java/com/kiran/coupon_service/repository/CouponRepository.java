package com.kiran.coupon_service.repository;

import com.kiran.coupon_service.entity.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponRepository extends JpaRepository<Coupon, String> {}