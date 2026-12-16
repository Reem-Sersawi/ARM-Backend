
package com.armshop.arm.service;

import com.armshop.arm.model.*;
import com.armshop.arm.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public WishlistService(
            WishlistRepository wishlistRepository,
            WishlistItemRepository wishlistItemRepository,
            UserRepository userRepository,
            ProductRepository productRepository) {

        this.wishlistRepository = wishlistRepository;
        this.wishlistItemRepository = wishlistItemRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    // Get or create wishlist for a user
    private Wishlist getOrCreateWishlist(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return wishlistRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Wishlist wishlist = new Wishlist();
                    wishlist.setUser(user);
                    return wishlistRepository.save(wishlist);
                });
    }

    // Get all wishlist items
    @Transactional(readOnly = true)
    public List<WishlistItem> getWishlistItems(Long userId) {

        userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return wishlistRepository.findByUserId(userId)
                .map(wishlist ->
                        wishlistItemRepository.findByWishlistId(
                                wishlist.getId()))
                .orElse(List.of());
    }

    // Add product to wishlist
    @Transactional
    public WishlistItem addProduct(Long userId, Long productId) {

        Wishlist wishlist = getOrCreateWishlist(userId);

        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new RuntimeException("Product not found"));

        if (!product.isActive()) {
            throw new RuntimeException("Product is not available");
        }

        if (wishlistItemRepository
                .findByWishlistIdAndProductId(
                        wishlist.getId(), productId).isPresent()) {

            throw new RuntimeException(
                    "Product already exists in wishlist");
        }

        WishlistItem item = new WishlistItem();
        item.setWishlist(wishlist);
        item.setProduct(product);

        return wishlistItemRepository.save(item);
    }

    // Remove product from wishlist
    @Transactional
    public void removeProduct(Long userId, Long itemId) {

        Wishlist wishlist = wishlistRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new RuntimeException("Wishlist not found"));

        WishlistItem item = wishlistItemRepository.findById(itemId)
                .orElseThrow(() ->
                        new RuntimeException("Wishlist item not found"));

        if (!item.getWishlist().getId().equals(wishlist.getId())) {
            throw new RuntimeException(
                    "This item does not belong to your wishlist");
        }

        wishlistItemRepository.delete(item);
    }

    // Clear wishlist
    @Transactional
    public void clearWishlist(Long userId) {

        Wishlist wishlist = wishlistRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new RuntimeException("Wishlist not found"));

        List<WishlistItem> items =
                wishlistItemRepository.findByWishlistId(wishlist.getId());

        wishlistItemRepository.deleteAll(items);
    }
}
