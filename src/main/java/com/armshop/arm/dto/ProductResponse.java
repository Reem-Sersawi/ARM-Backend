package com.armshop.arm.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        String currency,
        BigDecimal displayPrice,
        String displayCurrency,
        Integer stockQuantity,
        boolean inStock,
        String imageUrl,
        boolean active,
        CategoryResponse category,
        LocalDateTime createdAt) {
}
