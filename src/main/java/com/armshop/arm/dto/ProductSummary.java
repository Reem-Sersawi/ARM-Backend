package com.armshop.arm.dto;

import com.armshop.arm.model.Product;

import java.math.BigDecimal;

public record ProductSummary(
        Long id,
        String name,
        BigDecimal price,
        String imageUrl,
        Integer stockQuantity,
        boolean active) {

    public static ProductSummary from(Product product) {
        return new ProductSummary(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getImageUrl(),
                product.getStockQuantity(),
                product.isActive());
    }
}
