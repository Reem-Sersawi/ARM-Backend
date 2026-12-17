package com.armshop.arm.service;

import com.armshop.arm.dto.AdminDashboardResponse;
import com.armshop.arm.dto.CustomerDashboardResponse;
import com.armshop.arm.dto.ProductSummary;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.integration.currency.Conversion;
import com.armshop.arm.integration.currency.CurrencyService;
import com.armshop.arm.model.Order;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.CartItemRepository;
import com.armshop.arm.repository.CartRepository;
import com.armshop.arm.repository.OrderItemRepository;
import com.armshop.arm.repository.OrderRepository;
import com.armshop.arm.repository.ProductRepository;
import com.armshop.arm.repository.UserRepository;
import com.armshop.arm.repository.WishlistItemRepository;
import com.armshop.arm.repository.WishlistRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class DashboardService {

    private static final int MAX_DAYS = 90;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final WishlistRepository wishlistRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final CurrencyService currencyService;

    public DashboardService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            WishlistRepository wishlistRepository,
            WishlistItemRepository wishlistItemRepository,
            CurrencyService currencyService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.wishlistRepository = wishlistRepository;
        this.wishlistItemRepository = wishlistItemRepository;
        this.currencyService = currencyService;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse adminSummary(int days, int lowStockThreshold, int topLimit) {

        if (days < 1 || days > MAX_DAYS) {
            throw new BadRequestException("days must be between 1 and " + MAX_DAYS);
        }
        if (lowStockThreshold < 0) {
            throw new BadRequestException("lowStockThreshold cannot be negative");
        }
        if (topLimit < 1 || topLimit > 20) {
            throw new BadRequestException("top must be between 1 and 20");
        }

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Order.Status status : Order.Status.values()) {
            byStatus.put(status.name(), 0L);
        }
        for (Object[] row : orderRepository.countGroupedByStatus()) {
            byStatus.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }

        long totalOrders = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long activeOrders = orderRepository.countByStatusNot(Order.Status.CANCELLED);
        BigDecimal revenue = scale(toBigDecimal(orderRepository.sumTotalExcludingStatus(Order.Status.CANCELLED)));
        BigDecimal average = activeOrders == 0
                ? BigDecimal.ZERO.setScale(2)
                : revenue.divide(BigDecimal.valueOf(activeOrders), 2, RoundingMode.HALF_UP);

        List<ProductSummary> lowStock = productRepository
                .findTop10ByStockQuantityLessThanEqualOrderByStockQuantityAsc(lowStockThreshold)
                .stream()
                .map(ProductSummary::from)
                .toList();

        List<AdminDashboardResponse.TopProduct> topProducts = new ArrayList<>();
        for (Object[] row : orderItemRepository.findTopSellingProducts(
                Order.Status.CANCELLED, PageRequest.of(0, topLimit))) {
            topProducts.add(new AdminDashboardResponse.TopProduct(
                    ((Number) row[0]).longValue(),
                    (String) row[1],
                    ((Number) row[2]).longValue(),
                    scale(toBigDecimal(row[3]))));
        }

        return new AdminDashboardResponse(
                currencyService.baseCurrency(),
                revenue,
                totalOrders,
                activeOrders,
                average,
                byStatus,
                userRepository.countByRole(User.Role.CUSTOMER),
                productRepository.count(),
                productRepository.countByActiveTrue(),
                productRepository.countByStockQuantityLessThanEqual(lowStockThreshold),
                lowStockThreshold,
                lowStock,
                topProducts,
                salesByDay(days));
    }

    private List<AdminDashboardResponse.DailySales> salesByDay(int days) {
        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.minusDays(days - 1L);

        Map<LocalDate, long[]> counts = new TreeMap<>();
        Map<LocalDate, BigDecimal> totals = new TreeMap<>();
        for (LocalDate day = firstDay; !day.isAfter(today); day = day.plusDays(1)) {
            counts.put(day, new long[]{0});
            totals.put(day, BigDecimal.ZERO);
        }

        for (Order order : orderRepository.findByCreatedAtGreaterThanEqualAndStatusNot(
                firstDay.atStartOfDay(), Order.Status.CANCELLED)) {
            if (order.getCreatedAt() == null) {
                continue;
            }
            LocalDate day = order.getCreatedAt().toLocalDate();
            if (counts.containsKey(day)) {
                counts.get(day)[0]++;
                totals.merge(day, order.getTotalAmount(), BigDecimal::add);
            }
        }

        List<AdminDashboardResponse.DailySales> result = new ArrayList<>();
        counts.forEach((day, count) -> result.add(
                new AdminDashboardResponse.DailySales(day, count[0], scale(totals.get(day)))));
        return result;
    }

    @Transactional(readOnly = true)
    public CustomerDashboardResponse customerSummary(Long userId, String displayCurrency) {
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException.of("User", userId);
        }

        BigDecimal spent = scale(toBigDecimal(orderRepository.sumTotalForUserExcludingStatus(
                userId, Order.Status.CANCELLED)));
        Conversion display = currencyService.convert(spent, displayCurrency);

        long wishlistCount = wishlistRepository.findByUserId(userId)
                .map(w -> wishlistItemRepository.countByWishlistId(w.getId()))
                .orElse(0L);

        long cartCount = cartRepository.findByUserId(userId)
                .map(c -> cartItemRepository.findByCartId(c.getId()).stream()
                        .mapToLong(item -> item.getQuantity())
                        .sum())
                .orElse(0L);

        String lastStatus = orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .findFirst()
                .map(order -> order.getStatus().name())
                .orElse(null);

        return new CustomerDashboardResponse(
                orderRepository.countByUserId(userId),
                spent,
                currencyService.baseCurrency(),
                display.amount(),
                display.currency(),
                wishlistCount,
                cartCount,
                lastStatus);
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        return new BigDecimal(value.toString());
    }

    private static BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
