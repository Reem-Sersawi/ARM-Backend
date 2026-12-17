package com.armshop.arm.service;

import com.armshop.arm.dto.WishlistItemResponse;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ForbiddenOperationException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.model.Product;
import com.armshop.arm.model.User;
import com.armshop.arm.model.Wishlist;
import com.armshop.arm.model.WishlistItem;
import com.armshop.arm.repository.ProductRepository;
import com.armshop.arm.repository.UserRepository;
import com.armshop.arm.repository.WishlistItemRepository;
import com.armshop.arm.repository.WishlistRepository;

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

    private Wishlist getOrCreateWishlist(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));

        return wishlistRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Wishlist wishlist = new Wishlist();
                    wishlist.setUser(user);
                    return wishlistRepository.save(wishlist);
                });
    }

    @Transactional(readOnly = true)
    public List<WishlistItemResponse> getWishlistItems(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException.of("User", userId);
        }

        return wishlistRepository.findByUserId(userId)
                .map(wishlist -> wishlistItemRepository.findByWishlistId(wishlist.getId())
                        .stream()
                        .map(WishlistItemResponse::from)
                        .toList())
                .orElse(List.of());
    }

    @Transactional
    public WishlistItemResponse addProduct(Long userId, Long productId) {
        Wishlist wishlist = getOrCreateWishlist(userId);

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));

        if (!product.isActive()) {
            throw new BadRequestException("Product is not available");
        }

        if (wishlistItemRepository
                .findByWishlistIdAndProductId(wishlist.getId(), productId)
                .isPresent()) {
            throw new ConflictException("Product already exists in wishlist");
        }

        WishlistItem item = new WishlistItem();
        item.setWishlist(wishlist);
        item.setProduct(product);

        return WishlistItemResponse.from(wishlistItemRepository.save(item));
    }

    @Transactional
    public void removeProduct(Long userId, Long itemId) {
        Wishlist wishlist = wishlistRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist not found"));

        WishlistItem item = wishlistItemRepository.findById(itemId)
                .orElseThrow(() -> ResourceNotFoundException.of("Wishlist item", itemId));

        if (!item.getWishlist().getId().equals(wishlist.getId())) {
            throw new ForbiddenOperationException("This item does not belong to your wishlist");
        }

        wishlistItemRepository.delete(item);
    }

    @Transactional
    public void clearWishlist(Long userId) {
        Wishlist wishlist = wishlistRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist not found"));

        wishlistItemRepository.deleteByWishlistId(wishlist.getId());
    }
}
