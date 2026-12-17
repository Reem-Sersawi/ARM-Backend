package com.armshop.arm.service.pricing;

import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.model.Coupon;
import com.armshop.arm.repository.CouponRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class PricingService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final CouponRepository couponRepository;
    private final ShippingFeeCalculator shippingFeeCalculator;
    private final BigDecimal taxRate;
    private final ShippingZone defaultZone;
    private final Clock clock;

    @Autowired
    public PricingService(
            CouponRepository couponRepository,
            ShippingFeeCalculator shippingFeeCalculator,
            @Value("${app.pricing.tax-rate:0.16}") BigDecimal taxRate,
            @Value("${app.pricing.default-shipping-zone:GAZA}") String defaultZone) {
        this(couponRepository, shippingFeeCalculator, taxRate,
                ShippingZone.fromValue(defaultZone), Clock.systemDefaultZone());
    }

    public PricingService(
            CouponRepository couponRepository,
            ShippingFeeCalculator shippingFeeCalculator,
            BigDecimal taxRate,
            ShippingZone defaultZone,
            Clock clock) {
        if (taxRate == null || taxRate.signum() < 0 || taxRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Tax rate must be between 0 and 1");
        }
        this.couponRepository = couponRepository;
        this.shippingFeeCalculator = shippingFeeCalculator;
        this.taxRate = taxRate;
        this.defaultZone = defaultZone;
        this.clock = clock;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public PriceBreakdown calculate(
            List<PricedLine> lines,
            String couponCode,
            String shippingZone,
            boolean lockCoupon) {

        if (lines == null || lines.isEmpty()) {
            throw new BadRequestException("Cart is empty");
        }

        BigDecimal subtotal = lines.stream()
                .map(PricedLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        Coupon coupon = resolveCoupon(couponCode, subtotal, lockCoupon);
        BigDecimal discount = coupon != null
                ? discountFor(coupon, subtotal)
                : BigDecimal.ZERO.setScale(2);

        BigDecimal afterDiscount = subtotal.subtract(discount);

        ShippingZone zone = shippingZone == null || shippingZone.isBlank()
                ? defaultZone
                : ShippingZone.fromValue(shippingZone);

        BigDecimal shipping = shippingFeeCalculator.calculate(zone, afterDiscount)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal tax = afterDiscount.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);

        BigDecimal total = afterDiscount.add(shipping).add(tax).setScale(2, RoundingMode.HALF_UP);

        return new PriceBreakdown(
                List.copyOf(lines), subtotal, discount, coupon,
                zone, shipping, taxRate, tax, total);
    }

    private Coupon resolveCoupon(String couponCode, BigDecimal subtotal, boolean lock) {
        if (couponCode == null || couponCode.isBlank()) {
            return null;
        }

        String code = couponCode.trim();
        Optional<Coupon> found = lock
                ? couponRepository.findByCodeForUpdate(code)
                : couponRepository.findByCodeIgnoreCase(code);

        Coupon coupon = found.orElseThrow(() ->
                new BadRequestException("Coupon code is not valid"));

        if (!coupon.isActive()) {
            throw new BadRequestException("Coupon is not active");
        }

        if (coupon.isExpired(LocalDateTime.now(clock))) {
            throw new BadRequestException("Coupon has expired");
        }

        if (coupon.isUsageLimitReached()) {
            throw new BadRequestException("Coupon usage limit has been reached");
        }

        if (coupon.getMinOrderAmount() != null
                && subtotal.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new BadRequestException(
                    "Coupon requires a minimum order of " + coupon.getMinOrderAmount());
        }

        return coupon;
    }

    static BigDecimal discountFor(Coupon coupon, BigDecimal subtotal) {
        BigDecimal discount = switch (coupon.getDiscountType()) {
            case PERCENTAGE -> subtotal
                    .multiply(coupon.getDiscountValue())
                    .divide(HUNDRED, 2, RoundingMode.HALF_UP);
            case FIXED_AMOUNT -> coupon.getDiscountValue();
        };

        return discount.min(subtotal).setScale(2, RoundingMode.HALF_UP);
    }
}
