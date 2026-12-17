package com.armshop.arm.service;

import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.model.Coupon;
import com.armshop.arm.repository.CouponRepository;
import com.armshop.arm.service.pricing.PriceBreakdown;
import com.armshop.arm.service.pricing.PricedLine;
import com.armshop.arm.service.pricing.PricingService;
import com.armshop.arm.service.pricing.ShippingZone;
import com.armshop.arm.service.pricing.ZoneShippingFeeCalculator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PricingServiceTest {

    private CouponRepository couponRepository;
    private PricingService pricingService;

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        couponRepository = mock(CouponRepository.class);
        pricingService = new PricingService(
                couponRepository,
                new ZoneShippingFeeCalculator(new BigDecimal("200")),
                new BigDecimal("0.16"),
                ShippingZone.GAZA,
                CLOCK);
    }

    private static List<PricedLine> lines(String price, int qty) {
        return List.of(new PricedLine(1L, "Watch", new BigDecimal(price), qty));
    }

    private static Coupon coupon(Coupon.DiscountType type, String value) {
        Coupon coupon = new Coupon();
        coupon.setCode("SAVE");
        coupon.setDiscountType(type);
        coupon.setDiscountValue(new BigDecimal(value));
        coupon.setActive(true);
        return coupon;
    }

    @Test
    void smallOrderPaysZoneShippingAndTax() {
        PriceBreakdown result = pricingService.calculate(lines("40.00", 2), null, "rafah", false);

        assertEquals(new BigDecimal("80.00"), result.subtotal());
        assertEquals(new BigDecimal("0.00"), result.discountAmount());
        assertEquals(ShippingZone.RAFAH, result.shippingZone());
        assertEquals(new BigDecimal("5.00"), result.shippingFee());
        assertEquals(new BigDecimal("12.80"), result.taxAmount());
        assertEquals(new BigDecimal("97.80"), result.total());
    }

    @Test
    void defaultZoneIsUsedWhenNoneIsGiven() {
        PriceBreakdown result = pricingService.calculate(lines("10.00", 1), null, null, false);

        assertEquals(ShippingZone.GAZA, result.shippingZone());
        assertEquals(new BigDecimal("3.00"), result.shippingFee());
    }

    @Test
    void percentageCouponAndFreeShippingAboveThreshold() {
        when(couponRepository.findByCodeIgnoreCase("SAVE"))
                .thenReturn(Optional.of(coupon(Coupon.DiscountType.PERCENTAGE, "10")));

        PriceBreakdown result = pricingService.calculate(lines("150.00", 2), "SAVE", "GAZA", false);

        assertEquals(new BigDecimal("300.00"), result.subtotal());
        assertEquals(new BigDecimal("30.00"), result.discountAmount());
        assertEquals(new BigDecimal("0.00"), result.shippingFee());
        assertEquals(new BigDecimal("43.20"), result.taxAmount());
        assertEquals(new BigDecimal("313.20"), result.total());
        assertEquals("SAVE", result.couponCode());
    }

    @Test
    void fixedDiscountNeverExceedsSubtotal() {
        when(couponRepository.findByCodeIgnoreCase("SAVE"))
                .thenReturn(Optional.of(coupon(Coupon.DiscountType.FIXED_AMOUNT, "500")));

        PriceBreakdown result = pricingService.calculate(lines("20.00", 1), "SAVE", "GAZA", false);

        assertEquals(new BigDecimal("20.00"), result.discountAmount());
        assertEquals(new BigDecimal("0.00"), result.taxAmount());
        assertEquals(new BigDecimal("3.00"), result.total());
    }

    @Test
    void checkoutLocksTheCoupon() {
        when(couponRepository.findByCodeForUpdate("SAVE"))
                .thenReturn(Optional.of(coupon(Coupon.DiscountType.FIXED_AMOUNT, "5")));

        pricingService.calculate(lines("20.00", 1), "SAVE", "GAZA", true);

        verify(couponRepository).findByCodeForUpdate("SAVE");
        verify(couponRepository, never()).findByCodeIgnoreCase(anyString());
    }

    @Test
    void rejectsExpiredCoupon() {
        Coupon expired = coupon(Coupon.DiscountType.PERCENTAGE, "10");
        expired.setExpiresAt(LocalDateTime.of(2026, 11, 30, 23, 59));
        when(couponRepository.findByCodeIgnoreCase("SAVE")).thenReturn(Optional.of(expired));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> pricingService.calculate(lines("50.00", 1), "SAVE", "GAZA", false));
        assertTrue(ex.getMessage().contains("expired"));
    }

    @Test
    void rejectsCouponBelowMinimumOrder() {
        Coupon withMinimum = coupon(Coupon.DiscountType.PERCENTAGE, "10");
        withMinimum.setMinOrderAmount(new BigDecimal("100"));
        when(couponRepository.findByCodeIgnoreCase("SAVE")).thenReturn(Optional.of(withMinimum));

        assertThrows(BadRequestException.class,
                () -> pricingService.calculate(lines("50.00", 1), "SAVE", "GAZA", false));
    }

    @Test
    void rejectsCouponWhenUsageLimitReached() {
        Coupon used = coupon(Coupon.DiscountType.PERCENTAGE, "10");
        used.setMaxUses(3);
        used.setUsedCount(3);
        when(couponRepository.findByCodeIgnoreCase("SAVE")).thenReturn(Optional.of(used));

        assertThrows(BadRequestException.class,
                () -> pricingService.calculate(lines("50.00", 1), "SAVE", "GAZA", false));
    }

    @Test
    void rejectsUnknownCouponAndZone() {
        when(couponRepository.findByCodeIgnoreCase("NOPE")).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class,
                () -> pricingService.calculate(lines("50.00", 1), "NOPE", "GAZA", false));
        assertThrows(BadRequestException.class,
                () -> pricingService.calculate(lines("50.00", 1), null, "LONDON", false));
    }

    @Test
    void rejectsEmptyCart() {
        assertThrows(BadRequestException.class,
                () -> pricingService.calculate(List.of(), null, "GAZA", false));
    }
}
