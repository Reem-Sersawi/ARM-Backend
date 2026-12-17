package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CreateOrderRequest(
        @NotBlank(message = "Shipping address is required")
        @Size(max = 500, message = "Shipping address cannot exceed 500 characters")
        String shippingAddress,

        @Size(max = 30, message = "Phone number cannot exceed 30 characters")
        String phone,

        @Size(max = 40, message = "Shipping zone cannot exceed 40 characters")
        String shippingZone,

        @Size(max = 40, message = "Coupon code cannot exceed 40 characters")
        String couponCode) {
}
