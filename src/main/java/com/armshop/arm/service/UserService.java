
package com.armshop.arm.service;

import com.armshop.arm.dto.ProfileUpdateRequest;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    private static final Set<String> ALLOWED_LANGUAGES =
            Set.of("ar", "en");

    private static final Set<String> ALLOWED_THEMES =
            Set.of("light", "dark");

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("User not found with ID: " + id));
    }

    public User registerUser(User user) {

        if (userRepository.existsByEmail(user.getEmail())) {
            throw new RuntimeException("Email already exists");
        }

        validatePreferences(
                user.getPreferredLanguage(),
                user.getPreferredTheme()
        );

        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole(User.Role.CUSTOMER);

        return userRepository.save(user);
    }

    public User loginUser(String email, String password) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("Invalid email or password"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("Invalid email or password");
        }

        return user;
    }

    public User updateUser(Long id, ProfileUpdateRequest request) {

        User user = getUserById(id);

        if (request.getFullName() != null
                && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName());
        }

        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }

        if (request.getPassword() != null
                && !request.getPassword().isBlank()) {

            if (request.getPassword().length() < 8) {
                throw new IllegalArgumentException(
                        "Password must be at least 8 characters");
            }

            user.setPassword(
                    passwordEncoder.encode(request.getPassword())
            );
        }

        if (request.getPreferredLanguage() != null) {
            validateLanguage(request.getPreferredLanguage());
            user.setPreferredLanguage(
                    request.getPreferredLanguage());
        }

        if (request.getPreferredTheme() != null) {
            validateTheme(request.getPreferredTheme());
            user.setPreferredTheme(
                    request.getPreferredTheme());
        }

        if (request.getEmailNotifications() != null) {
            user.setEmailNotifications(
                    request.getEmailNotifications());
        }

        return userRepository.save(user);
    }

    private void validatePreferences(String language, String theme) {
        validateLanguage(language);
        validateTheme(theme);
    }

    private void validateLanguage(String language) {
        if (language == null || !ALLOWED_LANGUAGES.contains(language)) {
            throw new IllegalArgumentException(
                    "Language must be ar or en");
        }
    }

    private void validateTheme(String theme) {
        if (theme == null || !ALLOWED_THEMES.contains(theme)) {
            throw new IllegalArgumentException(
                    "Theme must be light or dark");
        }
    }

    public void deleteUser(Long id) {
        User user = getUserById(id);
        userRepository.delete(user);
    }
}
