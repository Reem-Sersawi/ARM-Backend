package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductRequest(
        @NotBlank(message = "Product name is required")
        @Size(max = 200, message = "Product name cannot exceed 200 characters")
        String name,

        @Size(max = 5000, message = "Description cannot exceed 5000 characters")
        String description,

        @NotNull(message = "Product price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than zero")
        @Digits(integer = 8, fraction = 2, message = "Price can have at most 2 decimal places")
        BigDecimal price,

        @NotNull(message = "Stock quantity is required")
        @Min(value = 0, message = "Stock quantity cannot be negative")
        Integer stockQuantity,

        @Size(max = 500, message = "Image URL cannot exceed 500 characters")
        String imageUrl,

        Boolean active,

        Long categoryId,

        CategoryRef category) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CategoryRef(Long id) {
    }

    public Long effectiveCategoryId() {
        if (categoryId != null) {
            return categoryId;
        }
        return category != null ? category.id() : null;
    }

    @AssertTrue(message = "Product category is required")
    public boolean isCategoryProvided() {
        return effectiveCategoryId() != null;
    }
}
