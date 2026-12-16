
package com.armshop.arm.service;

import com.armshop.arm.model.Cart;
import com.armshop.arm.model.CartItem;
import com.armshop.arm.model.Product;
import com.armshop.arm.model.User;

import com.armshop.arm.repository.CartRepository;
import com.armshop.arm.repository.CartItemRepository;
import com.armshop.arm.repository.ProductRepository;
import com.armshop.arm.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository) {

        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    // Get or create customer's cart
    private Cart getOrCreateCart(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    cart.setUser(user);
                    return cartRepository.save(cart);
                });
    }

    // Get all items in customer's cart
    @Transactional
    public List<CartItem> getCartItems(Long userId) {

        Cart cart = getOrCreateCart(userId);

        return cartItemRepository.findByCartId(cart.getId());
    }

    // Add a product to cart
    @Transactional
    public CartItem addProductToCart(
            Long userId, Long productId, Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new RuntimeException("Quantity must be greater than zero");
        }

        Cart cart = getOrCreateCart(userId);

        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new RuntimeException("Product not found"));

        if (!product.isActive()) {
            throw new RuntimeException("Product is not available");
        }

        List<CartItem> items =
                cartItemRepository.findByCartId(cart.getId());

        for (CartItem item : items) {

            if (item.getProduct().getId().equals(productId)) {

                int newQuantity = item.getQuantity() + quantity;

                if (newQuantity > product.getStockQuantity()) {
                    throw new RuntimeException("Not enough stock");
                }

                item.setQuantity(newQuantity);

                return cartItemRepository.save(item);
            }
        }

        if (quantity > product.getStockQuantity()) {
            throw new RuntimeException("Not enough stock");
        }

        CartItem cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(quantity);

        return cartItemRepository.save(cartItem);
    }

    // Update item quantity
    @Transactional
    public CartItem updateCartItemQuantity(
            Long userId, Long cartItemId, Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new RuntimeException("Quantity must be greater than zero");
        }

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new RuntimeException("Cart not found"));

        CartItem item = cartItemRepository.findById(cartItemId)
                .orElseThrow(() ->
                        new RuntimeException("Cart item not found"));

        if (!item.getCart().getId().equals(cart.getId())) {
            throw new RuntimeException("Item does not belong to this cart");
        }

        Product product = item.getProduct();

        if (quantity > product.getStockQuantity()) {
            throw new RuntimeException("Not enough stock");
        }

        item.setQuantity(quantity);

        return cartItemRepository.save(item);
    }

    // Remove one item from cart
    @Transactional
    public void removeCartItem(Long userId, Long cartItemId) {

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new RuntimeException("Cart not found"));

        CartItem item = cartItemRepository.findById(cartItemId)
                .orElseThrow(() ->
                        new RuntimeException("Cart item not found"));

        if (!item.getCart().getId().equals(cart.getId())) {
            throw new RuntimeException("Item does not belong to this cart");
        }

        cartItemRepository.delete(item);
    }

    // Clear customer's cart
    @Transactional
    public void clearCart(Long userId) {

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new RuntimeException("Cart not found"));

        cartItemRepository.deleteByCartId(cart.getId());
    }
}
