package com.armshop.arm.service;

import com.armshop.arm.common.PageRequests;
import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.InvoiceResponse;
import com.armshop.arm.dto.OrderItemResponse;
import com.armshop.arm.dto.OrderResponse;
import com.armshop.arm.dto.OrderStatusHistoryResponse;
import com.armshop.arm.dto.QuoteResponse;
import com.armshop.arm.event.LowStockEvent;
import com.armshop.arm.event.OrderPlacedEvent;
import com.armshop.arm.event.OrderStatusChangedEvent;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.integration.currency.Conversion;
import com.armshop.arm.integration.currency.CurrencyService;
import com.armshop.arm.model.Cart;
import com.armshop.arm.model.CartItem;
import com.armshop.arm.model.Coupon;
import com.armshop.arm.model.Order;
import com.armshop.arm.model.OrderItem;
import com.armshop.arm.model.OrderStatusHistory;
import com.armshop.arm.model.Product;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.CartItemRepository;
import com.armshop.arm.repository.CartRepository;
import com.armshop.arm.repository.CouponRepository;
import com.armshop.arm.repository.OrderItemRepository;
import com.armshop.arm.repository.OrderRepository;
import com.armshop.arm.repository.OrderStatusHistoryRepository;
import com.armshop.arm.repository.ProductRepository;
import com.armshop.arm.repository.UserRepository;
import com.armshop.arm.repository.spec.OrderSpecifications;
import com.armshop.arm.service.pricing.PriceBreakdown;
import com.armshop.arm.service.pricing.PricedLine;
import com.armshop.arm.service.pricing.PricingService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private static final Set<String> ORDER_SORT_FIELDS =
            Set.of("id", "createdAt", "totalAmount", "status");

    private static final Map<Order.Status, Set<Order.Status>> TRANSITIONS = Map.of(
            Order.Status.PENDING, EnumSet.of(Order.Status.CONFIRMED, Order.Status.CANCELLED),
            Order.Status.CONFIRMED, EnumSet.of(Order.Status.SHIPPED, Order.Status.CANCELLED),
            Order.Status.SHIPPED, EnumSet.of(Order.Status.DELIVERED),
            Order.Status.DELIVERED, EnumSet.noneOf(Order.Status.class),
            Order.Status.CANCELLED, EnumSet.noneOf(Order.Status.class));

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final CouponRepository couponRepository;
    private final PricingService pricingService;
    private final CurrencyService currencyService;
    private final ApplicationEventPublisher eventPublisher;
    private final int lowStockThreshold;

    public OrderService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            OrderStatusHistoryRepository historyRepository,
            CouponRepository couponRepository,
            PricingService pricingService,
            CurrencyService currencyService,
            ApplicationEventPublisher eventPublisher,
            @Value("${app.inventory.low-stock-threshold:5}") int lowStockThreshold) {

        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
        this.couponRepository = couponRepository;
        this.pricingService = pricingService;
        this.currencyService = currencyService;
        this.eventPublisher = eventPublisher;
        this.lowStockThreshold = lowStockThreshold;
    }

    @Transactional(readOnly = true)
    public QuoteResponse quote(
            Long userId, String shippingZone, String couponCode, String displayCurrency) {

        List<CartItem> cartItems = cartItemsOf(userId);
        List<PricedLine> lines = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            Product product = cartItem.getProduct();
            checkAvailability(product, cartItem.getQuantity());
            lines.add(new PricedLine(
                    product.getId(), product.getName(), product.getPrice(), cartItem.getQuantity()));
        }

        PriceBreakdown breakdown = pricingService.calculate(lines, couponCode, shippingZone, false);
        Conversion display = currencyService.convert(breakdown.total(), displayCurrency);

        List<QuoteResponse.Line> quoteLines = breakdown.lines().stream()
                .map(line -> new QuoteResponse.Line(
                        line.productId(), line.productName(), line.unitPrice(),
                        line.quantity(), line.lineTotal()))
                .toList();

        return new QuoteResponse(
                quoteLines,
                breakdown.subtotal(),
                breakdown.discountAmount(),
                breakdown.couponCode(),
                breakdown.shippingZone().name(),
                breakdown.shippingFee(),
                breakdown.taxRate(),
                breakdown.taxAmount(),
                breakdown.total(),
                currencyService.baseCurrency(),
                display.amount(),
                display.currency());
    }

    @Transactional
    public OrderResponse createOrder(
            Long userId,
            String shippingAddress,
            String phone,
            String shippingZone,
            String couponCode) {

        if (shippingAddress == null || shippingAddress.isBlank()) {
            throw new BadRequestException("Shipping address is required");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Cart is empty"));

        List<CartItem> cartItems = new ArrayList<>(cartItemRepository.findByCartId(cart.getId()));
        if (cartItems.isEmpty()) {
            throw new BadRequestException("Cart is empty");
        }

        cartItems.sort(Comparator.comparing(item -> item.getProduct().getId()));

        List<Product> lockedProducts = new ArrayList<>();
        List<PricedLine> lines = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            Long productId = cartItem.getProduct().getId();
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));

            checkAvailability(product, cartItem.getQuantity());

            lockedProducts.add(product);
            lines.add(new PricedLine(
                    product.getId(), product.getName(), product.getPrice(), cartItem.getQuantity()));
        }

        PriceBreakdown breakdown = pricingService.calculate(lines, couponCode, shippingZone, true);

        Order order = new Order();
        order.setUser(user);
        order.setStatus(Order.Status.PENDING);
        order.setShippingAddress(shippingAddress.trim());
        order.setPhone(phone);
        order.setShippingZone(breakdown.shippingZone().name());
        order.setSubtotal(breakdown.subtotal());
        order.setDiscountAmount(breakdown.discountAmount());
        order.setCouponCode(breakdown.couponCode());
        order.setShippingFee(breakdown.shippingFee());
        order.setTaxAmount(breakdown.taxAmount());
        order.setTotalAmount(breakdown.total());

        order = orderRepository.save(order);
        order.setInvoiceNumber(invoiceNumberFor(order.getId()));
        order = orderRepository.save(order);

        recordHistory(order, null, Order.Status.PENDING);

        List<OrderItemResponse> itemResponses = new ArrayList<>();

        for (int i = 0; i < cartItems.size(); i++) {
            CartItem cartItem = cartItems.get(i);
            Product product = lockedProducts.get(i);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setPrice(product.getPrice());
            itemResponses.add(OrderItemResponse.from(orderItemRepository.save(orderItem)));

            int remaining = product.getStockQuantity() - cartItem.getQuantity();
            product.setStockQuantity(remaining);
            productRepository.save(product);

            if (remaining <= lowStockThreshold) {
                eventPublisher.publishEvent(
                        new LowStockEvent(product.getId(), product.getName(), remaining));
            }
        }

        Coupon coupon = breakdown.appliedCoupon();
        if (coupon != null) {
            coupon.setUsedCount(coupon.getUsedCount() + 1);
            couponRepository.save(coupon);
        }

        cartItemRepository.deleteByCartId(cart.getId());

        log.info("Order {} ({}) created for user {}: total {}",
                order.getId(), order.getInvoiceNumber(), userId, order.getTotalAmount());

        eventPublisher.publishEvent(new OrderPlacedEvent(
                order.getId(),
                order.getInvoiceNumber(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPreferredLanguage(),
                user.isEmailNotifications(),
                breakdown.itemCount(),
                order.getTotalAmount(),
                currencyService.baseCurrency()));

        return OrderResponse.from(order, itemResponses, currencyService.baseCurrency());
    }

    private void checkAvailability(Product product, Integer quantity) {
        if (!product.isActive()) {
            throw new BadRequestException("Product is not available: " + product.getName());
        }
        if (quantity == null || quantity <= 0) {
            throw new BadRequestException("Invalid product quantity");
        }
        if (quantity > product.getStockQuantity()) {
            throw new ConflictException("Not enough stock for: " + product.getName());
        }
    }

    private List<CartItem> cartItemsOf(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException.of("User", userId);
        }
        List<CartItem> items = cartRepository.findByUserId(userId)
                .map(cart -> cartItemRepository.findByCartId(cart.getId()))
                .orElse(List.of());
        if (items.isEmpty()) {
            throw new BadRequestException("Cart is empty");
        }
        return items;
    }

    static String invoiceNumberFor(Long orderId) {
        return String.format("INV-%d-%06d", Year.now().getValue(), orderId);
    }

    private Order findOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
    }

    private OrderResponse toResponse(Order order, boolean withItems) {
        List<OrderItemResponse> items = withItems
                ? orderItemRepository.findByOrderId(order.getId()).stream()
                        .map(OrderItemResponse::from)
                        .toList()
                : null;
        return OrderResponse.from(order, items, currencyService.baseCurrency());
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUser(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException.of("User", userId);
        }
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(order -> toResponse(order, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {
        return toResponse(findOrder(orderId), true);
    }

    @Transactional(readOnly = true)
    public List<OrderItemResponse> getOrderItems(Long orderId) {
        findOrder(orderId);
        return orderItemRepository.findByOrderId(orderId).stream()
                .map(OrderItemResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getOrderHistory(Long orderId) {
        findOrder(orderId);
        return historyRepository.findByOrderIdOrderByChangedAtDesc(orderId).stream()
                .map(OrderStatusHistoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll().stream()
                .map(order -> toResponse(order, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByStatus(Order.Status status) {
        return orderRepository.findByStatus(status).stream()
                .map(order -> toResponse(order, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> searchOrders(
            Order.Status status,
            Long userId,
            String keyword,
            LocalDate from,
            LocalDate to,
            int page,
            int size,
            String sortBy,
            String direction) {

        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("'from' date cannot be after 'to' date");
        }

        Pageable pageable = PageRequests.of(page, size, sortBy, direction, ORDER_SORT_FIELDS);

        LocalDateTime fromDate = from != null ? from.atStartOfDay() : null;
        LocalDateTime toDate = to != null ? to.plusDays(1).atStartOfDay() : null;

        return PageResponse.from(
                orderRepository.findAll(
                        OrderSpecifications.filter(status, userId,
                                PageRequests.normalizeKeyword(keyword), fromDate, toDate),
                        pageable),
                order -> toResponse(order, false));
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(Long orderId, String displayCurrency) {
        Order order = findOrder(orderId);
        OrderResponse details = toResponse(order, true);
        Conversion display = currencyService.convert(details.totalAmount(), displayCurrency);

        String invoiceNumber = order.getInvoiceNumber() != null
                ? order.getInvoiceNumber()
                : invoiceNumberFor(order.getId());

        return new InvoiceResponse(
                invoiceNumber,
                order.getId(),
                order.getCreatedAt(),
                order.getStatus(),
                details.customerName(),
                details.customerEmail(),
                order.getShippingAddress(),
                order.getPhone(),
                order.getShippingZone(),
                details.items(),
                details.subtotal(),
                details.discountAmount(),
                details.couponCode(),
                details.shippingFee(),
                details.taxAmount(),
                details.totalAmount(),
                currencyService.baseCurrency(),
                display.amount(),
                display.currency(),
                display.rate());
    }

    private static boolean isValidTransition(Order.Status from, Order.Status to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, Order.Status newStatus) {

        if (newStatus == null) {
            throw new BadRequestException("Order status is required");
        }

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));

        Order.Status previousStatus = order.getStatus();

        if (previousStatus == newStatus) {
            return toResponse(order, false);
        }

        if (!isValidTransition(previousStatus, newStatus)) {
            throw new ConflictException("Invalid order status transition from "
                    + previousStatus + " to " + newStatus);
        }

        boolean stockRestored = false;

        if (newStatus == Order.Status.CANCELLED) {
            restoreStock(orderId);
            releaseCoupon(order.getCouponCode());
            stockRestored = true;
        }

        order.setStatus(newStatus);
        Order saved = orderRepository.save(order);
        recordHistory(saved, previousStatus, newStatus);

        User user = saved.getUser();
        log.info("Order {} status {} -> {}", orderId, previousStatus, newStatus);

        eventPublisher.publishEvent(new OrderStatusChangedEvent(
                saved.getId(),
                saved.getInvoiceNumber(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPreferredLanguage(),
                user.isEmailNotifications(),
                previousStatus,
                newStatus,
                stockRestored));

        return toResponse(saved, false);
    }

    @Transactional
    public OrderResponse cancelByCustomer(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));

        if (order.getStatus() != Order.Status.PENDING) {
            throw new ConflictException(
                    "Only pending orders can be cancelled; please contact the store");
        }

        return updateOrderStatus(orderId, Order.Status.CANCELLED);
    }

    private void restoreStock(Long orderId) {
        List<OrderItem> items = new ArrayList<>(orderItemRepository.findByOrderId(orderId));
        items.sort(Comparator.comparing(item -> item.getProduct().getId()));

        for (OrderItem item : items) {
            Long productId = item.getProduct().getId();
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));
            product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            productRepository.save(product);
        }
    }

    private void releaseCoupon(String couponCode) {
        if (couponCode == null) {
            return;
        }
        couponRepository.findByCodeForUpdate(couponCode).ifPresent(coupon -> {
            if (coupon.getUsedCount() > 0) {
                coupon.setUsedCount(coupon.getUsedCount() - 1);
                couponRepository.save(coupon);
            }
        });
    }

    private void recordHistory(Order order, Order.Status previous, Order.Status next) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(previous);
        history.setNewStatus(next);
        historyRepository.save(history);
    }
}
