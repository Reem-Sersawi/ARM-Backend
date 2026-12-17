package com.armshop.arm.dto;

import java.math.BigDecimal;
import java.util.List;

public record BulkPriceUpdateResult(
        boolean dryRun,
        BigDecimal percentage,
        int affectedCount,
        List<Change> changes) {

    public record Change(Long productId, String productName, BigDecimal oldPrice, BigDecimal newPrice) {
    }
}
