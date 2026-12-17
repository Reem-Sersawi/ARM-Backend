package com.armshop.arm.event;

public record LowStockEvent(Long productId, String productName, int remainingQuantity) {
}
