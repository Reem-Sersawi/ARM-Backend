package com.armshop.arm.controller;

import com.armshop.arm.common.MessageResponse;
import com.armshop.arm.dto.CartItemResponse;
import com.armshop.arm.dto.CartSummaryResponse;
import com.armshop.arm.integration.currency.DisplayCurrencyResolver;
import com.armshop.arm.service.CartService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;
    private final DisplayCurrencyResolver currencyResolver;

    public CartController(CartService cartService, DisplayCurrencyResolver currencyResolver) {
        this.cartService = cartService;
        this.currencyResolver = currencyResolver;
    }

    @GetMapping("/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public List<CartItemResponse> getCartItems(@PathVariable Long userId) {
        return cartService.getCartItems(userId);
    }

    @GetMapping("/{userId}/summary")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public CartSummaryResponse getCartSummary(
            @PathVariable Long userId,
            @RequestParam(required = false) String currency) {
        return cartService.getCartSummary(userId, currencyResolver.resolve(currency));
    }

    @PostMapping("/{userId}/add")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public ResponseEntity<CartItemResponse> addProductToCart(
            @PathVariable Long userId,
            @RequestParam Long productId,
            @RequestParam Integer quantity) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartService.addProductToCart(userId, productId, quantity));
    }

    @PutMapping("/{userId}/items/{cartItemId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public CartItemResponse updateCartItemQuantity(
            @PathVariable Long userId,
            @PathVariable Long cartItemId,
            @RequestParam Integer quantity) {
        return cartService.updateCartItemQuantity(userId, cartItemId, quantity);
    }

    @DeleteMapping("/{userId}/items/{cartItemId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public MessageResponse removeCartItem(
            @PathVariable Long userId,
            @PathVariable Long cartItemId) {
        cartService.removeCartItem(userId, cartItemId);
        return new MessageResponse("Item removed from cart successfully");
    }

    @DeleteMapping("/{userId}/clear")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public MessageResponse clearCart(@PathVariable Long userId) {
        cartService.clearCart(userId);
        return new MessageResponse("Cart cleared successfully");
    }
}
