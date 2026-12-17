package com.armshop.arm.service;

import com.armshop.arm.dto.OrderResponse;
import com.armshop.arm.event.OrderPlacedEvent;
import com.armshop.arm.event.OrderStatusChangedEvent;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.integration.currency.CurrencyService;
import com.armshop.arm.model.*;
import com.armshop.arm.repository.*;
import com.armshop.arm.service.pricing.PricingService;
import com.armshop.arm.service.pricing.ShippingZone;
import com.armshop.arm.service.pricing.ZoneShippingFeeCalculator;
import com.armshop.arm.support.FixedRatesProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderServiceTest {

    private OrderRepository orderRepository;
    private OrderItemRepository orderItemRepository;
    private CartRepository cartRepository;
    private CartItemRepository cartItemRepository;
    private UserRepository userRepository;
    private ProductRepository productRepository;
    private OrderStatusHistoryRepository historyRepository;
    private CouponRepository couponRepository;
    private ApplicationEventPublisher eventPublisher;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        orderItemRepository = mock(OrderItemRepository.class);
        cartRepository = mock(CartRepository.class);
        cartItemRepository = mock(CartItemRepository.class);
        userRepository = mock(UserRepository.class);
        productRepository = mock(ProductRepository.class);
        historyRepository = mock(OrderStatusHistoryRepository.class);
        couponRepository = mock(CouponRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);

        PricingService pricingService = new PricingService(
                couponRepository,
                new ZoneShippingFeeCalculator(new BigDecimal("200")),
                new BigDecimal("0.16"),
                ShippingZone.GAZA,
                Clock.systemUTC());

        CurrencyService currencyService = new CurrencyService(
                new FixedRatesProvider(Map.of("ILS", new BigDecimal("3.70"))),
                "USD", "USD,ILS", 60);

        orderService = new OrderService(
                orderRepository, orderItemRepository, cartRepository, cartItemRepository,
                userRepository, productRepository, historyRepository, couponRepository,
                pricingService, currencyService, eventPublisher, 5);
    }

    private static User customer() {
        User user = new User();
        user.setId(7L);
        user.setFullName("Test Customer");
        user.setEmail("customer@test.local");
        user.setPreferredLanguage("ar");
        return user;
    }

    private static Product product(long id, String price, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName("Watch " + id);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(stock);
        product.setActive(true);
        return product;
    }

    @Test
    void checkoutPricesOrderReducesStockClearsCartAndPublishesEvent() {
        User user = customer();
        Cart cart = new Cart();
        cart.setId(8L);
        cart.setUser(user);

        Product product = product(11L, "150.00", 10);

        CartItem cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(2);

        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(7L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartId(8L)).thenReturn(List.of(cartItem));
        when(productRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            if (order.getId() == null) {
                order.setId(21L);
            }
            return order;
        });
        when(orderItemRepository.save(any(OrderItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse result = orderService.createOrder(
                7L, "Gaza City", "0590000000", "GAZA", null);

        assertEquals(new BigDecimal("300.00"), result.subtotal());
        assertEquals(new BigDecimal("0.00"), result.shippingFee());
        assertEquals(new BigDecimal("48.00"), result.taxAmount());
        assertEquals(new BigDecimal("348.00"), result.totalAmount());
        assertEquals(Order.Status.PENDING, result.status());
        assertTrue(result.invoiceNumber().startsWith("INV-"));
        assertEquals(1, result.items().size());

        assertEquals(8, product.getStockQuantity());
        verify(historyRepository).save(any(OrderStatusHistory.class));
        verify(cartItemRepository).deleteByCartId(8L);
        verify(eventPublisher).publishEvent(any(OrderPlacedEvent.class));
    }

    @Test
    void checkoutFailsWhenStockIsInsufficient() {
        User user = customer();
        Cart cart = new Cart();
        cart.setId(8L);

        Product product = product(11L, "150.00", 1);
        CartItem cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(2);

        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(7L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartId(8L)).thenReturn(List.of(cartItem));
        when(productRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(product));

        assertThrows(ConflictException.class,
                () -> orderService.createOrder(7L, "Gaza City", null, null, null));

        verify(orderRepository, never()).save(any());
        assertEquals(1, product.getStockQuantity());
    }

    @Test
    void checkoutRejectsEmptyCart() {
        Cart cart = new Cart();
        cart.setId(8L);

        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(cartRepository.findByUserId(7L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartId(8L)).thenReturn(List.of());

        assertThrows(BadRequestException.class,
                () -> orderService.createOrder(7L, "Gaza City", null, null, null));
    }

    private Order order(Order.Status status) {
        Order order = new Order();
        order.setId(21L);
        order.setUser(customer());
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("300.00"));
        order.setInvoiceNumber("INV-2026-000021");
        return order;
    }

    @Test
    void cancellingRestoresStockReleasesCouponAndRecordsHistory() {
        Order order = order(Order.Status.PENDING);
        order.setCouponCode("SAVE10");

        Product product = product(11L, "150.00", 4);
        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setQuantity(2);
        item.setPrice(new BigDecimal("150.00"));

        Coupon coupon = new Coupon();
        coupon.setCode("SAVE10");
        coupon.setUsedCount(1);

        when(orderRepository.findByIdForUpdate(21L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderId(21L)).thenReturn(List.of(item));
        when(productRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(product));
        when(couponRepository.findByCodeForUpdate("SAVE10")).thenReturn(Optional.of(coupon));
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse result = orderService.updateOrderStatus(21L, Order.Status.CANCELLED);

        assertEquals(Order.Status.CANCELLED, result.status());
        assertEquals(6, product.getStockQuantity());
        assertEquals(0, coupon.getUsedCount());
        verify(historyRepository).save(any(OrderStatusHistory.class));
        verify(eventPublisher).publishEvent(any(OrderStatusChangedEvent.class));
    }

    @Test
    void doesNotRestoreStockTwiceWhenAlreadyCancelled() {
        Order order = order(Order.Status.CANCELLED);
        when(orderRepository.findByIdForUpdate(21L)).thenReturn(Optional.of(order));

        OrderResponse result = orderService.updateOrderStatus(21L, Order.Status.CANCELLED);

        assertEquals(Order.Status.CANCELLED, result.status());
        verifyNoInteractions(orderItemRepository, productRepository, historyRepository);
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void rejectsInvalidStatusTransition() {
        when(orderRepository.findByIdForUpdate(21L))
                .thenReturn(Optional.of(order(Order.Status.DELIVERED)));

        assertThrows(ConflictException.class,
                () -> orderService.updateOrderStatus(21L, Order.Status.CANCELLED));

        verifyNoInteractions(orderItemRepository, productRepository, historyRepository);
    }

    @Test
    void customerCannotCancelConfirmedOrder() {
        when(orderRepository.findByIdForUpdate(21L))
                .thenReturn(Optional.of(order(Order.Status.CONFIRMED)));

        assertThrows(ConflictException.class, () -> orderService.cancelByCustomer(21L));
        verifyNoInteractions(productRepository);
    }
}
