package com.armshop.arm.dto;

public record RatingSummaryResponse(Long productId, double averageRating, long reviewCount) {
}
