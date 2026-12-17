package com.armshop.arm.controller;

import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.CreateOrderRequest;
import com.armshop.arm.dto.InvoiceResponse;
import com.armshop.arm.dto.OrderItemResponse;
import com.armshop.arm.dto.OrderResponse;
import com.armshop.arm.dto.OrderStatusHistoryResponse;
import com.armshop.arm.dto.QuoteRequest;
import com.armshop.arm.dto.QuoteResponse;
import com.armshop.arm.dto.UpdateOrderStatusRequest;
import com.armshop.arm.integration.currency.DisplayCurrencyResolver;
import com.armshop.arm.model.Order;
import com.armshop.arm.security.CurrentUserService;
import com.armshop.arm.service.OrderService;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final DisplayCurrencyResolver currencyResolver;
    private final CurrentUserService currentUserService;

    public OrderController(
            OrderService orderService,
            DisplayCurrencyResolver currencyResolver,
            CurrentUserService currentUserService) {
        this.orderService = orderService;
        this.currencyResolver = currencyResolver;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/{userId}/quote")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public QuoteResponse quote(
            @PathVariable Long userId,
            @Valid @RequestBody(required = false) QuoteRequest request,
            @RequestParam(required = false) String currency) {

        String zone = request != null ? request.shippingZone() : null;
        String coupon = request != null ? request.couponCode() : null;

        return orderService.quote(userId, zone, coupon, currencyResolver.resolve(currency));
    }

    @PostMapping("/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public ResponseEntity<OrderResponse> createOrder(
            @PathVariable Long userId,
            @Valid @RequestBody CreateOrderRequest request) {

        OrderResponse order = orderService.createOrder(
                userId,
                request.shippingAddress(),
                request.phone(),
                request.shippingZone(),
                request.couponCode());

        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public List<OrderResponse> getOrdersByUser(@PathVariable Long userId) {
        return orderService.getOrdersByUser(userId);
    }

    @GetMapping("/user/{userId}/page")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public PageResponse<OrderResponse> getOrdersByUserPage(
            @PathVariable Long userId,
            @RequestParam(required = false) Order.Status status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {
        return orderService.searchOrders(
                status, userId, null, null, null, page, size, sortBy, direction);
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public OrderResponse getOrderById(@PathVariable Long orderId) {
        return orderService.getOrderById(orderId);
    }

    @GetMapping("/{orderId}/items")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public List<OrderItemResponse> getOrderItems(@PathVariable Long orderId) {
        return orderService.getOrderItems(orderId);
    }

    @GetMapping("/{orderId}/history")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public List<OrderStatusHistoryResponse> getOrderStatusHistory(@PathVariable Long orderId) {
        return orderService.getOrderHistory(orderId);
    }

    @GetMapping("/{orderId}/invoice")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public InvoiceResponse getInvoice(
            @PathVariable Long orderId,
            @RequestParam(required = false) String currency) {
        return orderService.getInvoice(orderId, currencyResolver.resolve(currency));
    }

    @PostMapping("/{orderId}/cancel")
    @PreAuthorize("@userSecurity.isOrderOwner(#orderId, authentication)")
    public OrderResponse cancelOrder(@PathVariable Long orderId) {
        if (currentUserService.isStaffOrAdmin()) {
            return orderService.updateOrderStatus(orderId, Order.Status.CANCELLED);
        }
        return orderService.cancelByCustomer(orderId);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public List<OrderResponse> getAllOrders() {
        return orderService.getAllOrders();
    }

    @GetMapping("/page")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public PageResponse<OrderResponse> searchOrders(
            @RequestParam(required = false) Order.Status status,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {
        return orderService.searchOrders(
                status, userId, keyword, from, to, page, size, sortBy, direction);
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public List<OrderResponse> getOrdersByStatus(@PathVariable Order.Status status) {
        return orderService.getOrdersByStatus(status);
    }

    @PutMapping("/{orderId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public OrderResponse updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        return orderService.updateOrderStatus(orderId, request.status());
    }
}
