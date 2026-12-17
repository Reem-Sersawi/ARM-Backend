package com.armshop.arm.controller;

import com.armshop.arm.common.MessageResponse;
import com.armshop.arm.dto.WishlistItemResponse;
import com.armshop.arm.service.WishlistService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    @GetMapping("/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public List<WishlistItemResponse> getWishlistItems(@PathVariable Long userId) {
        return wishlistService.getWishlistItems(userId);
    }

    @PostMapping("/{userId}/add/{productId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public ResponseEntity<WishlistItemResponse> addProduct(
            @PathVariable Long userId,
            @PathVariable Long productId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(wishlistService.addProduct(userId, productId));
    }

    @DeleteMapping("/{userId}/items/{itemId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public MessageResponse removeProduct(
            @PathVariable Long userId,
            @PathVariable Long itemId) {
        wishlistService.removeProduct(userId, itemId);
        return new MessageResponse("Product removed from wishlist successfully");
    }

    @DeleteMapping("/{userId}/clear")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public MessageResponse clearWishlist(@PathVariable Long userId) {
        wishlistService.clearWishlist(userId);
        return new MessageResponse("Wishlist cleared successfully");
    }
}
