package com.armshop.arm.repository.spec;

import com.armshop.arm.model.User;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> filter(String keyword, User.Role role) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (keyword != null) {
                String pattern = SearchSupport.containsPattern(keyword);
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern, SearchSupport.ESCAPE),
                        cb.like(cb.lower(root.get("email")), pattern, SearchSupport.ESCAPE)));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
