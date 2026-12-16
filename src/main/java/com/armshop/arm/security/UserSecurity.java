
package com.armshop.arm.security;

import com.armshop.arm.model.Order;
import com.armshop.arm.repository.OrderRepository;
import com.armshop.arm.repository.UserRepository;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("userSecurity")
public class UserSecurity {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;

    public UserSecurity(
            UserRepository userRepository,
            OrderRepository orderRepository) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    public boolean isOwner(Long userId, Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        if (isAdmin(authentication)) {
            return true;
        }

        return userRepository.findById(userId)
                .map(user -> user.getEmail().equalsIgnoreCase(
                        authentication.getName()))
                .orElse(false);
    }

    public boolean isOrderOwner(
            Long orderId, Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        if (isAdmin(authentication)) {
            return true;
        }

        return orderRepository.findById(orderId)
                .map(order -> order.getUser().getEmail().equalsIgnoreCase(
                        authentication.getName()))
                .orElse(false);
    }
}
