package com.armshop.arm.dto;

import com.armshop.arm.model.CartItem;

import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        ProductSummary product,
        Integer quantity,
        BigDecimal lineTotal) {

    public static CartItemResponse from(CartItem item) {
        ProductSummary product = ProductSummary.from(item.getProduct());
        BigDecimal lineTotal = product.price()
                .multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(item.getId(), product, item.getQuantity(), lineTotal);
    }
}
