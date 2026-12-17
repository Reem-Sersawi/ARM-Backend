package com.armshop.arm.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record AdminDashboardResponse(
        String currency,
        BigDecimal totalRevenue,
        long totalOrders,
        long activeOrders,
        BigDecimal averageOrderValue,
        Map<String, Long> ordersByStatus,
        long totalCustomers,
        long totalProducts,
        long activeProducts,
        long lowStockCount,
        int lowStockThreshold,
        List<ProductSummary> lowStockProducts,
        List<TopProduct> topProducts,
        List<DailySales> salesByDay) {

    public record TopProduct(Long productId, String productName, long quantitySold, BigDecimal revenue) {
    }

    public record DailySales(LocalDate date, long orders, BigDecimal revenue) {
    }
}
