package com.armshop.arm.dto;

import com.armshop.arm.model.WishlistItem;

public record WishlistItemResponse(Long id, ProductSummary product) {

    public static WishlistItemResponse from(WishlistItem item) {
        return new WishlistItemResponse(item.getId(), ProductSummary.from(item.getProduct()));
    }
}
