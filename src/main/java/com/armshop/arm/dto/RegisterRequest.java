package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.armshop.arm.validation.OneOf;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 150, message = "Email cannot exceed 150 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        @Size(max = 30, message = "Phone number cannot exceed 30 characters")
        String phone,

        @OneOf(value = {"ar", "en"}, message = "Language must be ar or en")
        String preferredLanguage,

        @OneOf(value = {"light", "dark"}, message = "Theme must be light or dark")
        String preferredTheme,

        @OneOf(value = {"USD", "ILS", "JOD", "EUR"}, ignoreCase = true,
                message = "Currency must be one of USD, ILS, JOD, EUR")
        String preferredCurrency) {
}
