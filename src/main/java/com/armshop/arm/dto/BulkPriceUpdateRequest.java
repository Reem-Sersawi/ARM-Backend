package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BulkPriceUpdateRequest(
        @Size(max = 200, message = "A maximum of 200 products can be updated at once")
        List<@NotNull(message = "Product IDs cannot contain null values") Long> productIds,

        Long categoryId,

        @NotNull(message = "Percentage is required")
        @DecimalMin(value = "-90", message = "Percentage cannot be lower than -90")
        @DecimalMax(value = "200", message = "Percentage cannot be higher than 200")
        BigDecimal percentage,

        Boolean dryRun) {

    @AssertTrue(message = "Provide either productIds or categoryId (exactly one)")
    public boolean isTargetValid() {
        boolean hasIds = productIds != null && !productIds.isEmpty();
        return hasIds ^ (categoryId != null);
    }

    public boolean previewOnly() {
        return dryRun == null || dryRun;
    }
}
