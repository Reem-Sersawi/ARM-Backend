package com.armshop.arm.service;

import com.armshop.arm.dto.BulkPriceUpdateRequest;
import com.armshop.arm.dto.BulkPriceUpdateResult;
import com.armshop.arm.event.ProductsChangedEvent;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.integration.currency.CurrencyService;
import com.armshop.arm.model.Product;
import com.armshop.arm.repository.*;
import com.armshop.arm.support.FixedRatesProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductServiceTest {

    private ProductRepository productRepository;
    private CategoryRepository categoryRepository;
    private OrderItemRepository orderItemRepository;
    private ApplicationEventPublisher eventPublisher;
    private ProductService productService;

    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        orderItemRepository = mock(OrderItemRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);

        CurrencyService currencyService = new CurrencyService(
                new FixedRatesProvider(Map.of("ILS", new BigDecimal("3.70"))),
                "USD", "USD,ILS", 60);

        productService = new ProductService(
                productRepository, categoryRepository, orderItemRepository,
                mock(CartItemRepository.class), mock(WishlistItemRepository.class),
                mock(ReviewRepository.class), currencyService, eventPublisher);
    }

    private static Product product(long id, String price) {
        Product product = new Product();
        product.setId(id);
        product.setName("Watch " + id);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(3);
        product.setActive(true);
        return product;
    }

    @Test
    void bulkStatusRejectsDuplicateIds() {
        assertThrows(BadRequestException.class,
                () -> productService.bulkUpdateProductStatus(List.of(1L, 1L), false, "staff"));
        verifyNoInteractions(productRepository);
    }

    @Test
    void bulkStatusRejectsMissingActiveFlag() {
        assertThrows(BadRequestException.class,
                () -> productService.bulkUpdateProductStatus(List.of(1L), null, "staff"));
    }

    @Test
    void bulkStatusReportsMissingProducts() {
        when(productRepository.findAllByIdIn(List.of(1L, 2L))).thenReturn(List.of(product(1, "10")));

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> productService.bulkUpdateProductStatus(List.of(1L, 2L), false, "staff"));
        assertTrue(ex.getMessage().contains("2"));
        verify(productRepository, never()).saveAll(anyList());
    }

    @Test
    void bulkStatusUpdatesAllProducts() {
        Product first = product(1, "10");
        Product second = product(2, "20");
        when(productRepository.findAllByIdIn(List.of(1L, 2L))).thenReturn(List.of(first, second));

        int updated = productService.bulkUpdateProductStatus(List.of(1L, 2L), false, "staff");

        assertEquals(2, updated);
        assertFalse(first.isActive());
        assertFalse(second.isActive());
        verify(productRepository).saveAll(anyList());
        verify(eventPublisher).publishEvent(any(ProductsChangedEvent.class));
    }

    @Test
    void bulkPricePreviewDoesNotChangeAnything() {
        Product first = product(1, "100.00");
        Product second = product(2, "50.00");
        when(productRepository.findAllByIdIn(List.of(1L, 2L))).thenReturn(List.of(first, second));

        BulkPriceUpdateResult result = productService.bulkAdjustPrices(
                new BulkPriceUpdateRequest(List.of(1L, 2L), null, new BigDecimal("-10"), null),
                "staff");

        assertTrue(result.dryRun());
        assertEquals(new BigDecimal("90.00"), result.changes().get(0).newPrice());
        assertEquals(new BigDecimal("45.00"), result.changes().get(1).newPrice());
        assertEquals(new BigDecimal("100.00"), first.getPrice());
        verify(productRepository, never()).saveAll(anyList());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void bulkPriceConfirmedAppliesNewPrices() {
        Product first = product(1, "100.00");
        when(productRepository.findAllByIdIn(List.of(1L))).thenReturn(List.of(first));

        productService.bulkAdjustPrices(
                new BulkPriceUpdateRequest(List.of(1L), null, new BigDecimal("15"), false),
                "staff");

        assertEquals(new BigDecimal("115.00"), first.getPrice());
        verify(productRepository).saveAll(anyList());
        verify(eventPublisher).publishEvent(any(ProductsChangedEvent.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchUsesValidatedPageRequest() {
        Page<Product> empty = new PageImpl<>(List.of());
        when(productRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(empty);

        productService.searchAndFilterProducts(
                " casio ", 3L, false, null, null, 1, 5, "price", "ASC", false, "USD");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findAll(any(Specification.class), pageable.capture());
        assertEquals(1, pageable.getValue().getPageNumber());
        assertEquals(5, pageable.getValue().getPageSize());
        assertNotNull(pageable.getValue().getSort().getOrderFor("price"));
    }

    @Test
    void rejectsInvalidPagingAndPriceRange() {
        assertThrows(BadRequestException.class, () -> productService.searchAndFilterProducts(
                null, null, null, null, null, 0, 101, "price", "ASC", true, "USD"));
        assertThrows(BadRequestException.class, () -> productService.searchAndFilterProducts(
                null, null, null, null, null, 0, 10, "password", "ASC", true, "USD"));
        assertThrows(BadRequestException.class, () -> productService.searchAndFilterProducts(
                null, null, null, new BigDecimal("50"), new BigDecimal("10"),
                0, 10, "price", "ASC", true, "USD"));
    }

    @Test
    void inactiveProductIsHiddenFromCustomers() {
        Product hidden = product(5, "10.00");
        hidden.setActive(false);
        when(productRepository.findById(5L)).thenReturn(Optional.of(hidden));

        assertThrows(ResourceNotFoundException.class,
                () -> productService.getProduct(5L, false, "USD"));
        assertEquals(5L, productService.getProduct(5L, true, "USD").id());
    }

    @Test
    void displayPriceIsConvertedToRequestedCurrency() {
        Product watch = product(1, "100.00");
        when(productRepository.findById(1L)).thenReturn(Optional.of(watch));

        var response = productService.getProduct(1L, false, "ILS");

        assertEquals(new BigDecimal("100.00"), response.price());
        assertEquals("USD", response.currency());
        assertEquals(new BigDecimal("370.00"), response.displayPrice());
        assertEquals("ILS", response.displayCurrency());
    }

    @Test
    void productWithOrdersCannotBeDeleted() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1, "10.00")));
        when(orderItemRepository.existsByProductId(1L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> productService.deleteProduct(1L));
        verify(productRepository, never()).delete(any(Product.class));
    }
}
