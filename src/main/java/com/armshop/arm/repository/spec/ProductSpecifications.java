package com.armshop.arm.repository.spec;

import com.armshop.arm.model.Product;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> filter(
            String keyword,
            Long categoryId,
            Boolean active,
            BigDecimal minPrice,
            BigDecimal maxPrice) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (keyword != null) {
                String pattern = SearchSupport.containsPattern(keyword);
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, SearchSupport.ESCAPE),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("description"), "")),
                                pattern, SearchSupport.ESCAPE)));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
