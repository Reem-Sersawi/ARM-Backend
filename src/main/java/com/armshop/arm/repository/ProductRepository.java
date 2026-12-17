package com.armshop.arm.repository;

import com.armshop.arm.model.Product;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>,
        JpaSpecificationExecutor<Product> {

    List<Product> findByCategoryId(Long categoryId);

    List<Product> findByCategoryIdAndActiveTrue(Long categoryId);

    List<Product> findByActiveTrue();

    List<Product> findByNameContainingIgnoreCase(String name);

    List<Product> findByNameContainingIgnoreCaseAndActiveTrue(String name);

    List<Product> findByNameIgnoreCase(String name);

    List<Product> findAllByIdIn(List<Long> ids);

    boolean existsByCategoryId(Long categoryId);

    long countByActiveTrue();

    long countByStockQuantityLessThanEqual(Integer threshold);

    List<Product> findTop10ByStockQuantityLessThanEqualOrderByStockQuantityAsc(Integer threshold);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

}
