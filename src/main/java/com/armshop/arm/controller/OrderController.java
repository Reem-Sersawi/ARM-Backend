
package com.armshop.arm.controller;

import com.armshop.arm.model.Order;
import com.armshop.arm.model.OrderItem;
import com.armshop.arm.model.OrderStatusHistory;
import com.armshop.arm.repository.OrderStatusHistoryRepository;
import com.armshop.arm.service.OrderService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderStatusHistoryRepository historyRepository;

    public OrderController(
            OrderService orderService,
            OrderStatusHistoryRepository historyRepository) {

        this.orderService = orderService;
        this.historyRepository = historyRepository;
    }

    @PostMapping("/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public Order createOrder(
            @PathVariable Long userId,
            @RequestBody CreateOrderRequest request) {

        return orderService.createOrder(
                userId,
                request.getShippingAddress(),
                request.getPhone()
        );
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public List<Order> getOrdersByUser(@PathVariable Long userId) {
        return orderService.getOrdersByUser(userId);
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public Order getOrderById(@PathVariable Long orderId) {
        return orderService.getOrderById(orderId);
    }

    @GetMapping("/{orderId}/items")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public List<OrderItem> getOrderItems(@PathVariable Long orderId) {
        return orderService.getOrderItems(orderId);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public List<Order> getAllOrders() {
        return orderService.getAllOrders();
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public List<Order> getOrdersByStatus(
            @PathVariable Order.Status status) {
        return orderService.getOrdersByStatus(status);
    }

    @PutMapping("/{orderId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public Order updateOrderStatus(
            @PathVariable Long orderId,
            @RequestBody UpdateOrderStatusRequest request) {

        return orderService.updateOrderStatus(
                orderId,
                request.getStatus()
        );
    }

    @GetMapping("/{orderId}/history")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public List<OrderStatusHistory> getOrderStatusHistory(
            @PathVariable Long orderId) {

        return historyRepository
                .findByOrderIdOrderByChangedAtDesc(orderId);
    }

    public static class CreateOrderRequest {

        private String shippingAddress;
        private String phone;

        public String getShippingAddress() {
            return shippingAddress;
        }

        public void setShippingAddress(String shippingAddress) {
            this.shippingAddress = shippingAddress;
        }

        public String getPhone() {
            return phone;
        }

        public void setPhone(String phone) {
            this.phone = phone;
        }
    }

    public static class UpdateOrderStatusRequest {

        private Order.Status status;

        public Order.Status getStatus() {
            return status;
        }

        public void setStatus(Order.Status status) {
            this.status = status;
        }
    }
}
