package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.armshop.arm.validation.OneOf;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProfileUpdateRequest(
        @Pattern(regexp = "^$|^.{2,120}$",
                message = "Full name must be empty or between 2 and 120 characters")
        String fullName,

        @Size(max = 30, message = "Phone number cannot exceed 30 characters")
        String phone,

        @Pattern(regexp = "^$|^.{8,72}$",
                message = "Password must be empty or between 8 and 72 characters")
        String password,

        String currentPassword,

        @OneOf(value = {"ar", "en"}, message = "Language must be ar or en")
        String preferredLanguage,

        @OneOf(value = {"light", "dark"}, message = "Theme must be light or dark")
        String preferredTheme,

        @OneOf(value = {"USD", "ILS", "JOD", "EUR"}, ignoreCase = true,
                message = "Currency must be one of USD, ILS, JOD, EUR")
        String preferredCurrency,

        Boolean emailNotifications) {
}
