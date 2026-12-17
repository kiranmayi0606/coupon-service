package com.kiran.coupon_service.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "coupons")
public class Coupon {

    @Id
    private String id;

    @Column(name = "service_type", nullable = false)
    private String serviceType;

    @Column(name = "discount_amount", nullable = false)
    private String discountAmount;

    @Column(name = "expiration_date", nullable = false)
    private LocalDate expirationDate;

    @Column(name = "recipient_name")
    private String recipientName;

    @Column(name = "recipient_email")
    private String recipientEmail;

    @Column(name = "uses_allowed")
    private Integer usesAllowed; // null = Unlimited

    @Column(name = "remaining_uses")
    private Integer remainingUses; // null = Unlimited

    @Column(name = "redemption_count", nullable = false)
    private int redemptionCount = 0;

    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(name = "pass_url")
    private String passUrl;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "last_redeemed_at")
    private Instant lastRedeemedAt;

    public boolean isUnlimited() { return usesAllowed == null; }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(String discountAmount) { this.discountAmount = discountAmount; }
    public LocalDate getExpirationDate() { return expirationDate; }
    public void setExpirationDate(LocalDate expirationDate) { this.expirationDate = expirationDate; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }
    public Integer getUsesAllowed() { return usesAllowed; }
    public void setUsesAllowed(Integer usesAllowed) { this.usesAllowed = usesAllowed; }
    public Integer getRemainingUses() { return remainingUses; }
    public void setRemainingUses(Integer remainingUses) { this.remainingUses = remainingUses; }
    public int getRedemptionCount() { return redemptionCount; }
    public void setRedemptionCount(int redemptionCount) { this.redemptionCount = redemptionCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPassUrl() { return passUrl; }
    public void setPassUrl(String passUrl) { this.passUrl = passUrl; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastRedeemedAt() { return lastRedeemedAt; }
    public void setLastRedeemedAt(Instant lastRedeemedAt) { this.lastRedeemedAt = lastRedeemedAt; }
}