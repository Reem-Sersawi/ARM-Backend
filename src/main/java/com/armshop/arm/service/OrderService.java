
package com.armshop.arm.service;

import com.armshop.arm.model.*;
import com.armshop.arm.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderStatusHistoryRepository historyRepository;

    public OrderService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            OrderStatusHistoryRepository historyRepository) {

        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
    }

    // Create order from customer's cart
    @Transactional
    public Order createOrder(
            Long userId,
            String shippingAddress,
            String phone) {

        if (shippingAddress == null || shippingAddress.isBlank()) {
            throw new RuntimeException("Shipping address is required");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new RuntimeException("Cart not found"));

        List<CartItem> cartItems =
                cartItemRepository.findByCartId(cart.getId());

        if (cartItems.isEmpty()) {
            throw new RuntimeException("Cart is empty");
        }

        BigDecimal totalAmount = BigDecimal.ZERO;

        // Check stock and calculate total
        for (CartItem cartItem : cartItems) {

            Product product = productRepository
                    .findById(cartItem.getProduct().getId())
                    .orElseThrow(() ->
                            new RuntimeException("Product not found"));

            if (!product.isActive()) {
                throw new RuntimeException(
                        "Product is not available: " + product.getName());
            }

            if (cartItem.getQuantity() == null
                    || cartItem.getQuantity() <= 0) {
                throw new RuntimeException("Invalid product quantity");
            }

            if (cartItem.getQuantity() > product.getStockQuantity()) {
                throw new RuntimeException(
                        "Not enough stock for: " + product.getName());
            }

            BigDecimal itemTotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()));

            totalAmount = totalAmount.add(itemTotal);
        }

        // Create order
        Order order = new Order();
        order.setUser(user);
        order.setTotalAmount(totalAmount);
        order.setShippingAddress(shippingAddress);
        order.setPhone(phone);
        order.setStatus(Order.Status.PENDING);

        order = orderRepository.save(order);

        // Record initial order status
        OrderStatusHistory initialHistory = new OrderStatusHistory();
        initialHistory.setOrder(order);
        initialHistory.setPreviousStatus(null);
        initialHistory.setNewStatus(Order.Status.PENDING);
        historyRepository.save(initialHistory);

        // Create order items and decrease stock
        for (CartItem cartItem : cartItems) {

            Product product = productRepository
                    .findById(cartItem.getProduct().getId())
                    .orElseThrow(() ->
                            new RuntimeException("Product not found"));

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setPrice(product.getPrice());

            orderItemRepository.save(orderItem);

            product.setStockQuantity(
                    product.getStockQuantity() - cartItem.getQuantity());

            productRepository.save(product);
        }

        // Clear cart after successful order creation
        cartItemRepository.deleteByCartId(cart.getId());

        return order;
    }

    // Get all orders of a customer
    public List<Order> getOrdersByUser(Long userId) {

        if (!userRepository.existsById(userId)) {
            throw new RuntimeException("User not found");
        }

        return orderRepository.findByUserId(userId);
    }

    // Get order by ID
    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new RuntimeException("Order not found"));
    }

    // Get items of an order
    public List<OrderItem> getOrderItems(Long orderId) {
        getOrderById(orderId);
        return orderItemRepository.findByOrderId(orderId);
    }

    // Get all orders
    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    // Get orders by status
    public List<Order> getOrdersByStatus(Order.Status status) {
        return orderRepository.findByStatus(status);
    }

    // Check whether the requested status transition is allowed
    private boolean isValidStatusTransition(
            Order.Status currentStatus,
            Order.Status newStatus) {

        switch (currentStatus) {
            case PENDING:
                return newStatus == Order.Status.CONFIRMED
                        || newStatus == Order.Status.CANCELLED;

            case CONFIRMED:
                return newStatus == Order.Status.SHIPPED
                        || newStatus == Order.Status.CANCELLED;

            case SHIPPED:
                return newStatus == Order.Status.DELIVERED;

            case DELIVERED:
            case CANCELLED:
                return false;

            default:
                return false;
        }
    }

    // Update order status and save its history
    @Transactional
    public Order updateOrderStatus(
            Long orderId,
            Order.Status newStatus) {

        if (newStatus == null) {
            throw new IllegalArgumentException(
                    "Order status is required");
        }

        Order order = getOrderById(orderId);
        Order.Status previousStatus = order.getStatus();

        if (previousStatus == newStatus) {
            return order;
        }

        if (!isValidStatusTransition(previousStatus, newStatus)) {
            throw new IllegalStateException(
                    "Invalid order status transition from "
                    + previousStatus + " to " + newStatus);
        }

        order.setStatus(newStatus);

        Order savedOrder = orderRepository.save(order);

        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(savedOrder);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);

        historyRepository.save(history);

        return savedOrder;
    }
}
