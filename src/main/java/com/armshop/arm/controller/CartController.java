
package com.armshop.arm.controller;

import com.armshop.arm.model.CartItem;
import com.armshop.arm.service.CartService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping("/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public List<CartItem> getCartItems(@PathVariable Long userId) {
        return cartService.getCartItems(userId);
    }

    @PostMapping("/{userId}/add")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public CartItem addProductToCart(
            @PathVariable Long userId,
            @RequestParam Long productId,
            @RequestParam Integer quantity) {

        return cartService.addProductToCart(userId, productId, quantity);
    }

    @PutMapping("/{userId}/items/{cartItemId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public CartItem updateCartItemQuantity(
            @PathVariable Long userId,
            @PathVariable Long cartItemId,
            @RequestParam Integer quantity) {

        return cartService.updateCartItemQuantity(
                userId, cartItemId, quantity);
    }

    @DeleteMapping("/{userId}/items/{cartItemId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public String removeCartItem(
            @PathVariable Long userId,
            @PathVariable Long cartItemId) {

        cartService.removeCartItem(userId, cartItemId);
        return "Item removed from cart successfully";
    }

    @DeleteMapping("/{userId}/clear")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public String clearCart(@PathVariable Long userId) {
        cartService.clearCart(userId);
        return "Cart cleared successfully";
    }
}
