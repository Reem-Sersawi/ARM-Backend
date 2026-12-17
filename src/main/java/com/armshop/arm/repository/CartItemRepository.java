package com.armshop.arm.repository;

import com.armshop.arm.model.CartItem;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByCartId(Long cartId);

    void deleteByCartId(Long cartId);

    void deleteByProductId(Long productId);
}
