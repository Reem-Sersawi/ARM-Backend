package com.armshop.arm.event;

import java.util.List;

public record ProductsChangedEvent(String operation, String performedBy, List<Long> productIds) {
}
