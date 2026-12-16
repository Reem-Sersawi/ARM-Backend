
package com.armshop.arm.controller;

import com.armshop.arm.model.WishlistItem;
import com.armshop.arm.service.WishlistService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    // Get user's wishlist
    @GetMapping("/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public List<WishlistItem> getWishlistItems(
            @PathVariable Long userId) {

        return wishlistService.getWishlistItems(userId);
    }

    // Add product to wishlist
    @PostMapping("/{userId}/add/{productId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public WishlistItem addProduct(
            @PathVariable Long userId,
            @PathVariable Long productId) {

        return wishlistService.addProduct(userId, productId);
    }

    // Remove item from wishlist
    @DeleteMapping("/{userId}/items/{itemId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public String removeProduct(
            @PathVariable Long userId,
            @PathVariable Long itemId) {

        wishlistService.removeProduct(userId, itemId);

        return "Product removed from wishlist successfully";
    }

    // Clear wishlist
    @DeleteMapping("/{userId}/clear")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public String clearWishlist(
            @PathVariable Long userId) {

        wishlistService.clearWishlist(userId);

        return "Wishlist cleared successfully";
    }
}
