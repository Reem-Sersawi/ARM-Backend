package com.armshop.arm.service.pricing;

import java.math.BigDecimal;

public interface ShippingFeeCalculator {

    BigDecimal calculate(ShippingZone zone, BigDecimal amountAfterDiscount);
}
