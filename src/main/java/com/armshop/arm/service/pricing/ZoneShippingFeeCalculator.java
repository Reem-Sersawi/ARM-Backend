package com.armshop.arm.service.pricing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class ZoneShippingFeeCalculator implements ShippingFeeCalculator {

    private final BigDecimal freeShippingThreshold;

    public ZoneShippingFeeCalculator(
            @Value("${app.pricing.free-shipping-threshold:200}") BigDecimal freeShippingThreshold) {
        this.freeShippingThreshold = freeShippingThreshold;
    }

    @Override
    public BigDecimal calculate(ShippingZone zone, BigDecimal amountAfterDiscount) {
        if (freeShippingThreshold != null
                && freeShippingThreshold.signum() > 0
                && amountAfterDiscount.compareTo(freeShippingThreshold) >= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return zone.getFee().setScale(2);
    }
}
