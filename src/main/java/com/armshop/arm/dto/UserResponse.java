package com.armshop.arm.dto;

import com.armshop.arm.model.User;

import java.time.LocalDateTime;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        User.Role role,
        String preferredLanguage,
        String preferredTheme,
        String preferredCurrency,
        boolean emailNotifications,
        LocalDateTime createdAt) {

    public static UserResponse from(User user, String defaultCurrency) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getPreferredLanguage(),
                user.getPreferredTheme(),
                user.getPreferredCurrency() != null
                        ? user.getPreferredCurrency()
                        : defaultCurrency,
                user.isEmailNotifications(),
                user.getCreatedAt());
    }
}
