package com.armshop.arm.controller;

import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.BulkPriceUpdateRequest;
import com.armshop.arm.dto.BulkPriceUpdateResult;
import com.armshop.arm.dto.BulkProductStatusRequest;
import com.armshop.arm.dto.ProductImportResult;
import com.armshop.arm.dto.ProductRequest;
import com.armshop.arm.dto.ProductResponse;
import com.armshop.arm.integration.currency.DisplayCurrencyResolver;
import com.armshop.arm.security.CurrentUserService;
import com.armshop.arm.service.ProductImportService;
import com.armshop.arm.service.ProductService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final ProductImportService productImportService;
    private final DisplayCurrencyResolver currencyResolver;
    private final CurrentUserService currentUserService;

    public ProductController(
            ProductService productService,
            ProductImportService productImportService,
            DisplayCurrencyResolver currencyResolver,
            CurrentUserService currentUserService) {
        this.productService = productService;
        this.productImportService = productImportService;
        this.currencyResolver = currencyResolver;
        this.currentUserService = currentUserService;
    }

    public record BulkStatusResult(int updatedCount, boolean active) {
    }

    private boolean staffView() {
        return currentUserService.isStaffOrAdmin();
    }

    @GetMapping
    public List<ProductResponse> getAllProducts(
            @RequestParam(required = false) String currency) {
        return productService.getAllProducts(staffView(), currencyResolver.resolve(currency));
    }

    @GetMapping("/active")
    public List<ProductResponse> getActiveProducts(
            @RequestParam(required = false) String currency) {
        return productService.getActiveProducts(currencyResolver.resolve(currency));
    }

    @GetMapping("/page")
    public PageResponse<ProductResponse> getProductsPage(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            @RequestParam(required = false) String currency) {

        return productService.searchAndFilterProducts(
                keyword, categoryId, active, minPrice, maxPrice,
                page, size, sortBy, direction,
                staffView(), currencyResolver.resolve(currency));
    }

    @GetMapping("/{id}")
    public ProductResponse getProductById(
            @PathVariable Long id,
            @RequestParam(required = false) String currency) {
        return productService.getProduct(id, staffView(), currencyResolver.resolve(currency));
    }

    @GetMapping("/category/{categoryId}")
    public List<ProductResponse> getProductsByCategory(
            @PathVariable Long categoryId,
            @RequestParam(required = false) String currency) {
        return productService.getProductsByCategory(
                categoryId, staffView(), currencyResolver.resolve(currency));
    }

    @GetMapping("/search")
    public List<ProductResponse> searchProducts(
            @RequestParam String name,
            @RequestParam(required = false) String currency) {
        return productService.searchProducts(name, staffView(), currencyResolver.resolve(currency));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ProductResponse> addProduct(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.addProduct(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ProductResponse updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {
        return productService.updateProduct(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/bulk/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public BulkStatusResult bulkUpdateProductStatus(
            @Valid @RequestBody BulkProductStatusRequest request) {

        int updated = productService.bulkUpdateProductStatus(
                request.getProductIds(),
                request.getActive(),
                currentUserService.currentEmail().orElse("unknown"));

        return new BulkStatusResult(updated, request.getActive());
    }

    @PutMapping("/bulk/price")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public BulkPriceUpdateResult bulkAdjustPrices(
            @Valid @RequestBody BulkPriceUpdateRequest request) {
        return productService.bulkAdjustPrices(
                request, currentUserService.currentEmail().orElse("unknown"));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ProductImportResult> importProducts(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "true") boolean dryRun) {

        ProductImportResult result = productImportService.importCsv(
                file, dryRun, currentUserService.currentEmail().orElse("unknown"));

        boolean rejected = !dryRun && !result.applied();
        return ResponseEntity.status(rejected ? HttpStatus.BAD_REQUEST : HttpStatus.OK).body(result);
    }
}
