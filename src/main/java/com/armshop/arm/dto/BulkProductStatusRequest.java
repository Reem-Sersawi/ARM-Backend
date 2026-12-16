
package com.armshop.arm.dto;

import java.util.List;

public class BulkProductStatusRequest {

    private List<Long> productIds;
    private boolean active;

    public List<Long> getProductIds() {
        return productIds;
    }

    public void setProductIds(List<Long> productIds) {
        this.productIds = productIds;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
