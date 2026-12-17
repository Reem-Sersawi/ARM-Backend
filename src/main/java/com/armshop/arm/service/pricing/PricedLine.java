package com.armshop.arm.service.pricing;

import java.math.BigDecimal;

public record PricedLine(Long productId, String productName, BigDecimal unitPrice, int quantity) {

    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
