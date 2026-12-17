package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record QuoteRequest(
        @Size(max = 40, message = "Shipping zone cannot exceed 40 characters")
        String shippingZone,

        @Size(max = 40, message = "Coupon code cannot exceed 40 characters")
        String couponCode) {
}
