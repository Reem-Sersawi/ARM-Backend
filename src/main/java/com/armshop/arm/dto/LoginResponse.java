
package com.armshop.arm.dto;

import com.armshop.arm.model.User;
import java.time.LocalDateTime;

public class LoginResponse {

    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private User.Role role;
    private LocalDateTime createdAt;

    private String preferredLanguage;
    private String preferredTheme;
    private boolean emailNotifications;

    public LoginResponse(User user) {
        this.id = user.getId();
        this.fullName = user.getFullName();
        this.email = user.getEmail();
        this.phone = user.getPhone();
        this.role = user.getRole();
        this.createdAt = user.getCreatedAt();

        this.preferredLanguage = user.getPreferredLanguage();
        this.preferredTheme = user.getPreferredTheme();
        this.emailNotifications = user.isEmailNotifications();
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public User.Role getRole() {
        return role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public String getPreferredTheme() {
        return preferredTheme;
    }

    public boolean isEmailNotifications() {
        return emailNotifications;
    }
}
