package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class BulkProductStatusRequest {

    @NotEmpty(message = "At least one product ID is required")
    @Size(max = 200, message = "A maximum of 200 products can be updated at once")
    private List<@NotNull(message = "Product IDs cannot contain null values") Long> productIds;

    @NotNull(message = "Active status (true or false) is required")
    private Boolean active;

    public List<Long> getProductIds() {
        return productIds;
    }

    public void setProductIds(List<Long> productIds) {
        this.productIds = productIds;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
