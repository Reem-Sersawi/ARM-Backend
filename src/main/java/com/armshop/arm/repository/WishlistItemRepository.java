package com.armshop.arm.repository;

import com.armshop.arm.model.WishlistItem;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

    List<WishlistItem> findByWishlistId(Long wishlistId);

    Optional<WishlistItem> findByWishlistIdAndProductId(
            Long wishlistId, Long productId);

    void deleteByWishlistIdAndProductId(Long wishlistId, Long productId);

    void deleteByWishlistId(Long wishlistId);

    void deleteByProductId(Long productId);

    long countByWishlistId(Long wishlistId);
}
