package com.armshop.arm.repository.spec;

import com.armshop.arm.model.Order;
import com.armshop.arm.model.User;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class OrderSpecifications {

    private OrderSpecifications() {
    }

    public static Specification<Order> filter(
            Order.Status status,
            Long userId,
            String keyword,
            LocalDateTime fromDate,
            LocalDateTime toDate) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<Order, User> user = root.join("user");

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (userId != null) {
                predicates.add(cb.equal(user.get("id"), userId));
            }
            if (keyword != null) {
                String pattern = SearchSupport.containsPattern(keyword);
                predicates.add(cb.or(
                        cb.like(cb.lower(user.get("fullName")), pattern, SearchSupport.ESCAPE),
                        cb.like(cb.lower(user.get("email")), pattern, SearchSupport.ESCAPE),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("invoiceNumber"), "")),
                                pattern, SearchSupport.ESCAPE)));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), toDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
