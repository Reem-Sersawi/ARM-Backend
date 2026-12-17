package com.armshop.arm.repository;

import com.armshop.arm.model.Order;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long>,
        JpaSpecificationExecutor<Order> {

    List<Order> findByUserId(Long userId);

    List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Order> findByStatus(Order.Status status);

    boolean existsByUserId(Long userId);

    boolean existsByIdAndUserEmailIgnoreCase(Long id, String email);

    long countByUserId(Long userId);

    long countByStatusNot(Order.Status status);

    List<Order> findByCreatedAtGreaterThanEqualAndStatusNot(
            LocalDateTime from, Order.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT o.status, COUNT(o) FROM Order o GROUP BY o.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status <> :excluded")
    Number sumTotalExcludingStatus(@Param("excluded") Order.Status excluded);

    @Query("""
            SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o
            WHERE o.user.id = :userId AND o.status <> :excluded
            """)
    Number sumTotalForUserExcludingStatus(
            @Param("userId") Long userId,
            @Param("excluded") Order.Status excluded);

}
