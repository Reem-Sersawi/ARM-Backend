package com.armshop.arm.repository;

import com.armshop.arm.model.Order;
import com.armshop.arm.model.OrderItem;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderId(Long orderId);

    long countByOrderId(Long orderId);

    boolean existsByProductId(Long productId);

    @Query("""
            SELECT oi.product.id, oi.product.name, SUM(oi.quantity), SUM(oi.price * oi.quantity)
            FROM OrderItem oi
            WHERE oi.order.status <> :excluded
            GROUP BY oi.product.id, oi.product.name
            ORDER BY SUM(oi.quantity) DESC
            """)
    List<Object[]> findTopSellingProducts(
            @Param("excluded") Order.Status excluded,
            Pageable pageable);
}
