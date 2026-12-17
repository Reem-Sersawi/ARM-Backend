package com.armshop.arm.service;

import com.armshop.arm.dto.CartItemResponse;
import com.armshop.arm.dto.CartSummaryResponse;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ForbiddenOperationException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.integration.currency.Conversion;
import com.armshop.arm.integration.currency.CurrencyService;
import com.armshop.arm.model.Cart;
import com.armshop.arm.model.CartItem;
import com.armshop.arm.model.Product;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.CartItemRepository;
import com.armshop.arm.repository.CartRepository;
import com.armshop.arm.repository.ProductRepository;
import com.armshop.arm.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {

    private static final int MAX_QUANTITY_PER_ITEM = 100;

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CurrencyService currencyService;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            CurrencyService currencyService) {

        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.currencyService = currencyService;
    }

    private Cart getOrCreateCart(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));

        return cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    cart.setUser(user);
                    return cartRepository.save(cart);
                });
    }

    private Cart findCart(Long userId) {
        return cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));
    }

    private static void validateQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new BadRequestException("Quantity must be greater than zero");
        }
        if (quantity > MAX_QUANTITY_PER_ITEM) {
            throw new BadRequestException(
                    "Quantity cannot exceed " + MAX_QUANTITY_PER_ITEM + " per product");
        }
    }

    @Transactional
    public List<CartItemResponse> getCartItems(Long userId) {
        Cart cart = getOrCreateCart(userId);
        return cartItemRepository.findByCartId(cart.getId()).stream()
                .map(CartItemResponse::from)
                .toList();
    }

    @Transactional
    public CartSummaryResponse getCartSummary(Long userId, String displayCurrency) {
        List<CartItemResponse> items = getCartItems(userId);

        BigDecimal subtotal = items.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int count = items.stream().mapToInt(CartItemResponse::quantity).sum();

        Conversion display = currencyService.convert(subtotal, displayCurrency);

        return new CartSummaryResponse(
                items, count, subtotal, currencyService.baseCurrency(),
                display.amount(), display.currency());
    }

    @Transactional
    public CartItemResponse addProductToCart(Long userId, Long productId, Integer quantity) {
        validateQuantity(quantity);

        Cart cart = getOrCreateCart(userId);

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));

        if (!product.isActive()) {
            throw new BadRequestException("Product is not available");
        }

        for (CartItem item : cartItemRepository.findByCartId(cart.getId())) {
            if (item.getProduct().getId().equals(productId)) {
                int newQuantity = item.getQuantity() + quantity;
                validateQuantity(newQuantity);
                if (newQuantity > product.getStockQuantity()) {
                    throw new ConflictException("Not enough stock");
                }
                item.setQuantity(newQuantity);
                return CartItemResponse.from(cartItemRepository.save(item));
            }
        }

        if (quantity > product.getStockQuantity()) {
            throw new ConflictException("Not enough stock");
        }

        CartItem cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(quantity);

        return CartItemResponse.from(cartItemRepository.save(cartItem));
    }

    private CartItem findOwnItem(Long userId, Long cartItemId) {
        Cart cart = findCart(userId);
        CartItem item = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> ResourceNotFoundException.of("Cart item", cartItemId));

        if (!item.getCart().getId().equals(cart.getId())) {
            throw new ForbiddenOperationException("Item does not belong to this cart");
        }
        return item;
    }

    @Transactional
    public CartItemResponse updateCartItemQuantity(Long userId, Long cartItemId, Integer quantity) {
        validateQuantity(quantity);

        CartItem item = findOwnItem(userId, cartItemId);

        if (quantity > item.getProduct().getStockQuantity()) {
            throw new ConflictException("Not enough stock");
        }

        item.setQuantity(quantity);
        return CartItemResponse.from(cartItemRepository.save(item));
    }

    @Transactional
    public void removeCartItem(Long userId, Long cartItemId) {
        cartItemRepository.delete(findOwnItem(userId, cartItemId));
    }

    @Transactional
    public void clearCart(Long userId) {
        cartItemRepository.deleteByCartId(findCart(userId).getId());
    }
}
