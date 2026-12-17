package com.armshop.arm.security;

import com.armshop.arm.repository.OrderRepository;
import com.armshop.arm.repository.UserRepository;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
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

    private boolean isAuthenticated(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private boolean hasAuthority(Authentication authentication, String authority) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> authority.equals(a.getAuthority()));
    }

    public boolean isAdmin(Authentication authentication) {
        return isAuthenticated(authentication)
                && hasAuthority(authentication, "ROLE_ADMIN");
    }

    public boolean isStaffOrAdmin(Authentication authentication) {
        return isAuthenticated(authentication)
                && (hasAuthority(authentication, "ROLE_ADMIN")
                    || hasAuthority(authentication, "ROLE_STAFF"));
    }

    public boolean isOwner(Long userId, Authentication authentication) {
        if (!isAuthenticated(authentication) || userId == null) {
            return false;
        }

        if (isAdmin(authentication)) {
            return true;
        }

        return userRepository.findById(userId)
                .map(user -> user.getEmail().equalsIgnoreCase(authentication.getName()))
                .orElse(false);
    }

    public boolean isOrderOwner(Long orderId, Authentication authentication) {
        if (!isAuthenticated(authentication) || orderId == null) {
            return false;
        }

        if (isStaffOrAdmin(authentication)) {
            return true;
        }

        return orderRepository.existsByIdAndUserEmailIgnoreCase(
                orderId, authentication.getName());
    }
}
