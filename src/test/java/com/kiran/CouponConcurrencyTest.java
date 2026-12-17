package com.kiran.coupon_service;

import com.kiran.coupon_service.dto.CouponResponse;
import com.kiran.coupon_service.dto.CreateCouponRequest;
import com.kiran.coupon_service.entity.Coupon;
import com.kiran.coupon_service.repository.CouponRepository;
import com.kiran.coupon_service.repository.RedemptionEventRepository;
import com.kiran.coupon_service.service.CouponService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.OptimisticLockingFailureException;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class CouponConcurrencyTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private CouponService couponService;

    @Autowired
    private CouponRepository couponRepository;

    @Autowired
    private RedemptionEventRepository redemptionEventRepository;

    @Test
    void concurrentRedemptionsOnSingleUseCoupon_onlyOneSucceeds() throws InterruptedException {
        // 1. Create a 1-use coupon
        CouponResponse created = couponService.create(new CreateCouponRequest(
            "Coffee & Bakery",
            "50% Off",
            LocalDate.now().plusDays(30),
            "Test User",
            "test@example.com",
            1
        ));

        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();
        AtomicInteger alreadyRedeemedCount = new AtomicInteger();
        AtomicInteger unexpectedErrorCount = new AtomicInteger();

        // 2. Spawn 20 threads that all fire at the exact same instant
        for (int i = 0; i < threadCount; i++) {
            final String idempotencyKey = "concurrent-req-" + i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    couponService.redeem(created.id(), created.signature(), idempotencyKey, "staff-" + idempotencyKey);
                    successCount.incrementAndGet();
                } catch (OptimisticLockingFailureException e) {
                    conflictCount.incrementAndGet();
                } catch (IllegalStateException e) {
                    alreadyRedeemedCount.incrementAndGet();
                } catch (Exception e) {
                    unexpectedErrorCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await();   // Wait until all 20 threads are poised
        startLatch.countDown(); // Release all 20 threads simultaneously
        doneLatch.await();    // Wait for all 20 threads to finish
        executor.shutdown();

        // 3. Assert zero double-spends
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get() + alreadyRedeemedCount.get()).isEqualTo(threadCount - 1);
        assertThat(unexpectedErrorCount.get()).isZero();

        // 4. Verify final database state
        Coupon finalCoupon = couponRepository.findById(created.id()).orElseThrow();
        assertThat(finalCoupon.getRemainingUses()).isZero();
        assertThat(finalCoupon.getRedemptionCount()).isEqualTo(1);
        assertThat(finalCoupon.getStatus()).isEqualTo("REDEEMED");
        assertThat(redemptionEventRepository.count()).isEqualTo(1);
    }
}