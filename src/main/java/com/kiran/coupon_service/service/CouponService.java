package com.kiran.coupon_service.service;

import com.kiran.coupon_service.dto.CouponResponse;
import com.kiran.coupon_service.dto.CreateCouponRequest;
import com.kiran.coupon_service.entity.Coupon;
import com.kiran.coupon_service.entity.RedemptionEvent;
import com.kiran.coupon_service.repository.CouponRepository;
import com.kiran.coupon_service.repository.RedemptionEventRepository;
import com.kiran.coupon_service.security.HmacSigner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class CouponService {

    private final CouponRepository couponRepo;
    private final RedemptionEventRepository eventRepo;
    private final HmacSigner hmacSigner;

    public CouponService(CouponRepository couponRepo,
                         RedemptionEventRepository eventRepo,
                         HmacSigner hmacSigner) {
        this.couponRepo = couponRepo;
        this.eventRepo = eventRepo;
        this.hmacSigner = hmacSigner;
    }

    @Transactional
    public CouponResponse create(CreateCouponRequest req) {
        Coupon c = new Coupon();
        c.setId(UUID.randomUUID().toString());
        c.setServiceType(req.serviceType());
        c.setDiscountAmount(req.discountAmount());
        c.setExpirationDate(req.expirationDate());
        c.setRecipientName(req.recipientName());
        c.setRecipientEmail(req.recipientEmail());
        c.setUsesAllowed(req.usesAllowed());
        c.setRemainingUses(req.usesAllowed());
        c.setStatus("ACTIVE");

        String sig = hmacSigner.sign(c.getId() + "|" + c.getExpirationDate());
        String redeemPayload = "/api/v1/coupons/" + c.getId() + "/redeem?sig=" + sig;
        String qrUrl = "https://api.qrserver.com/v1/create-qr-code/?size=280x280&data="
            + URLEncoder.encode(redeemPayload, StandardCharsets.UTF_8);
        c.setPassUrl(qrUrl);

        Coupon saved = couponRepo.save(c);
        return toResponse(saved, sig);
    }

    @Transactional
    public CouponResponse redeem(String couponId, String signature, String idempotencyKey, String actor) {
        Coupon coupon = couponRepo.findById(couponId)
            .orElseThrow(() -> new IllegalArgumentException("Coupon not found"));

        String payload = coupon.getId() + "|" + coupon.getExpirationDate();
        if (!hmacSigner.verify(payload, signature)) {
            throw new SecurityException("Invalid or forged QR signature");
        }

        if (eventRepo.existsByIdempotencyKey(idempotencyKey)) {
            return toResponse(coupon, signature);
        }

        if ("REDEEMED".equals(coupon.getStatus())) {
            throw new IllegalStateException("Coupon already fully redeemed");
        }
        if (LocalDate.now().isAfter(coupon.getExpirationDate())) {
            coupon.setStatus("EXPIRED");
            couponRepo.save(coupon);
            throw new IllegalStateException("Coupon has expired");
        }

        if (!coupon.isUnlimited()) {
            int updated = coupon.getRemainingUses() - 1;
            coupon.setRemainingUses(updated);
            if (updated <= 0) {
                coupon.setStatus("REDEEMED");
            }
        }
        coupon.setRedemptionCount(coupon.getRedemptionCount() + 1);
        coupon.setLastRedeemedAt(Instant.now());

        eventRepo.save(new RedemptionEvent(couponId, idempotencyKey, actor));
        return toResponse(couponRepo.save(coupon), signature);
    }

    private CouponResponse toResponse(Coupon c, String sig) {
        return new CouponResponse(
            c.getId(), c.getServiceType(), c.getDiscountAmount(), c.getExpirationDate(),
            c.getUsesAllowed(), c.getRemainingUses(), c.getRedemptionCount(),
            c.getStatus(), sig, c.getPassUrl()
        );
    }
}