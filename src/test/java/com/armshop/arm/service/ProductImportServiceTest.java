package com.armshop.arm.service;

import com.armshop.arm.dto.ProductImportResult;
import com.armshop.arm.event.ProductsChangedEvent;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.model.Category;
import com.armshop.arm.model.Product;
import com.armshop.arm.repository.CategoryRepository;
import com.armshop.arm.repository.ProductRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductImportServiceTest {

    private ProductRepository productRepository;
    private CategoryRepository categoryRepository;
    private ApplicationEventPublisher eventPublisher;
    private ProductImportService importService;

    private final Category menWatches = new Category();

    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        importService = new ProductImportService(productRepository, categoryRepository, eventPublisher);

        menWatches.setId(2L);
        menWatches.setName("Men");
        when(categoryRepository.findByNameIgnoreCase("Men")).thenReturn(Optional.of(menWatches));
        when(productRepository.findByNameIgnoreCase(anyString())).thenReturn(List.of());
        when(productRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static final String HEADER = "name,price,stockQuantity,category,active\n";

    @Test
    void dryRunValidatesWithoutSaving() {
        ProductImportResult result = importService.importContent(
                HEADER + "Casio A,49.99,10,Men,true\nSeiko B,120,3,Men,\n", true, "staff");

        assertTrue(result.dryRun());
        assertFalse(result.applied());
        assertEquals(2, result.totalRows());
        assertEquals(2, result.validRows());
        assertEquals(2, result.toCreate());
        assertTrue(result.errors().isEmpty());
        verify(productRepository, never()).saveAll(anyList());
    }

    @Test
    void invalidRowsAreReportedWithRowNumbersAndNothingIsSaved() {
        ProductImportResult result = importService.importContent(
                HEADER
                + "Casio A,49.99,10,Men,true\n"
                + "Bad Price,abc,1,Men,\n"
                + "No Category,10,1,Kids,\n"
                + "Casio A,10,1,Men,\n",
                false, "staff");

        assertFalse(result.applied());
        assertEquals(3, result.errors().size());
        assertEquals(3, result.errors().get(0).row());
        assertEquals(4, result.errors().get(1).row());
        assertEquals(5, result.errors().get(2).row());
        verify(productRepository, never()).saveAll(anyList());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void validFileCreatesAndUpdatesProducts() {
        Product existing = new Product();
        existing.setId(9L);
        existing.setName("Seiko B");
        existing.setPrice(new BigDecimal("100.00"));
        existing.setActive(true);
        when(productRepository.findByNameIgnoreCase("Seiko B")).thenReturn(List.of(existing));

        ProductImportResult result = importService.importContent(
                HEADER + "Casio A,49.99,10,Men,true\nSeiko B,120,3,Men,false\n", false, "staff");

        assertTrue(result.applied());
        assertEquals(1, result.toCreate());
        assertEquals(1, result.toUpdate());
        assertEquals(new BigDecimal("120.00"), existing.getPrice());
        assertFalse(existing.isActive());
        verify(productRepository).saveAll(anyList());
        verify(eventPublisher).publishEvent(any(ProductsChangedEvent.class));
    }

    @Test
    void missingRequiredColumnIsRejected() {
        assertThrows(BadRequestException.class,
                () -> importService.importContent("name,price\nA,1\n", true, "staff"));
    }
}
