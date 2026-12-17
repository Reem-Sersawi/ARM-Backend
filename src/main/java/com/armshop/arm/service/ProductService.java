package com.armshop.arm.service;

import com.armshop.arm.common.PageRequests;
import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.BulkPriceUpdateRequest;
import com.armshop.arm.dto.BulkPriceUpdateResult;
import com.armshop.arm.dto.CategoryResponse;
import com.armshop.arm.dto.ProductRequest;
import com.armshop.arm.dto.ProductResponse;
import com.armshop.arm.event.ProductsChangedEvent;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.integration.currency.Conversion;
import com.armshop.arm.integration.currency.CurrencyService;
import com.armshop.arm.model.Category;
import com.armshop.arm.model.Product;
import com.armshop.arm.repository.CartItemRepository;
import com.armshop.arm.repository.CategoryRepository;
import com.armshop.arm.repository.OrderItemRepository;
import com.armshop.arm.repository.ProductRepository;
import com.armshop.arm.repository.ReviewRepository;
import com.armshop.arm.repository.spec.ProductSpecifications;
import com.armshop.arm.repository.WishlistItemRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    static final int MAX_BULK_SIZE = 200;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MIN_PRICE = new BigDecimal("0.01");

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "name", "price", "stockQuantity", "createdAt");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final ReviewRepository reviewRepository;
    private final CurrencyService currencyService;
    private final ApplicationEventPublisher eventPublisher;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            OrderItemRepository orderItemRepository,
            CartItemRepository cartItemRepository,
            WishlistItemRepository wishlistItemRepository,
            ReviewRepository reviewRepository,
            CurrencyService currencyService,
            ApplicationEventPublisher eventPublisher) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartItemRepository = cartItemRepository;
        this.wishlistItemRepository = wishlistItemRepository;
        this.reviewRepository = reviewRepository;
        this.currencyService = currencyService;
        this.eventPublisher = eventPublisher;
    }

    public ProductResponse toResponse(Product product, String displayCurrency) {
        Conversion display = currencyService.convert(product.getPrice(), displayCurrency);
        int stock = product.getStockQuantity() != null ? product.getStockQuantity() : 0;

        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                currencyService.baseCurrency(),
                display.amount(),
                display.currency(),
                stock,
                stock > 0,
                product.getImageUrl(),
                product.isActive(),
                CategoryResponse.from(product.getCategory()),
                product.getCreatedAt());
    }

    private List<ProductResponse> toResponses(List<Product> products, String currency) {
        return products.stream().map(p -> toResponse(p, currency)).toList();
    }

    public Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", id));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts(boolean includeInactive, String currency) {
        List<Product> products = includeInactive
                ? productRepository.findAll()
                : productRepository.findByActiveTrue();
        return toResponses(products, currency);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getActiveProducts(String currency) {
        return toResponses(productRepository.findByActiveTrue(), currency);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(Long id, boolean includeInactive, String currency) {
        Product product = findProduct(id);
        if (!product.isActive() && !includeInactive) {
            throw ResourceNotFoundException.of("Product", id);
        }
        return toResponse(product, currency);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getProductsByCategory(
            Long categoryId, boolean includeInactive, String currency) {
        List<Product> products = includeInactive
                ? productRepository.findByCategoryId(categoryId)
                : productRepository.findByCategoryIdAndActiveTrue(categoryId);
        return toResponses(products, currency);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> searchProducts(
            String name, boolean includeInactive, String currency) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Search keyword is required");
        }
        String keyword = name.trim();
        List<Product> products = includeInactive
                ? productRepository.findByNameContainingIgnoreCase(keyword)
                : productRepository.findByNameContainingIgnoreCaseAndActiveTrue(keyword);
        return toResponses(products, currency);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> searchAndFilterProducts(
            String keyword,
            Long categoryId,
            Boolean active,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size,
            String sortBy,
            String direction,
            boolean includeInactive,
            String currency) {

        Pageable pageable = PageRequests.of(page, size, sortBy, direction, ALLOWED_SORT_FIELDS);

        if (minPrice != null && minPrice.signum() < 0) {
            throw new BadRequestException("Minimum price cannot be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("Minimum price cannot be greater than maximum price");
        }

        Boolean activeFilter = includeInactive ? active : Boolean.TRUE;

        return PageResponse.from(
                productRepository.findAll(
                        ProductSpecifications.filter(
                                PageRequests.normalizeKeyword(keyword),
                                categoryId, activeFilter, minPrice, maxPrice),
                        pageable),
                product -> toResponse(product, currency));
    }

    @Transactional
    public ProductResponse addProduct(ProductRequest request) {
        Product product = new Product();
        apply(product, request, true);
        Product saved = productRepository.save(product);
        log.info("Product {} created", saved.getId());
        return toResponse(saved, currencyService.baseCurrency());
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        Product product = findProduct(id);
        apply(product, request, false);
        return toResponse(productRepository.save(product), currencyService.baseCurrency());
    }

    private void apply(Product product, ProductRequest request, boolean creating) {
        Long categoryId = request.effectiveCategoryId();
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> ResourceNotFoundException.of("Category", categoryId));

        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setPrice(request.price().setScale(2, RoundingMode.HALF_UP));
        product.setStockQuantity(request.stockQuantity());
        product.setImageUrl(request.imageUrl());
        product.setCategory(category);

        if (request.active() != null) {
            product.setActive(request.active());
        } else if (creating) {
            product.setActive(true);
        }
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = findProduct(id);

        if (orderItemRepository.existsByProductId(id)) {
            throw new ConflictException(
                    "This product appears in orders and cannot be deleted; deactivate it instead");
        }

        cartItemRepository.deleteByProductId(id);
        wishlistItemRepository.deleteByProductId(id);
        reviewRepository.deleteByProductId(id);
        productRepository.delete(product);

        log.info("Product {} deleted", id);
    }

    @Transactional
    public int bulkUpdateProductStatus(List<Long> productIds, Boolean active, String performedBy) {

        if (active == null) {
            throw new BadRequestException("Active status (true or false) is required");
        }

        List<Product> products = loadAllOrFail(productIds);

        products.forEach(product -> product.setActive(active));
        productRepository.saveAll(products);

        log.info("Bulk status update: {} products set active={} by {}",
                products.size(), active, performedBy);

        eventPublisher.publishEvent(new ProductsChangedEvent(
                active ? "BULK_ACTIVATE" : "BULK_DEACTIVATE",
                performedBy,
                products.stream().map(Product::getId).toList()));

        return products.size();
    }

    @Transactional
    public BulkPriceUpdateResult bulkAdjustPrices(BulkPriceUpdateRequest request, String performedBy) {

        List<Product> products;
        if (request.categoryId() != null) {
            if (!categoryRepository.existsById(request.categoryId())) {
                throw ResourceNotFoundException.of("Category", request.categoryId());
            }
            products = productRepository.findByCategoryId(request.categoryId());
            if (products.size() > MAX_BULK_SIZE) {
                throw new BadRequestException(
                        "This category has more than " + MAX_BULK_SIZE + " products");
            }
        } else {
            products = loadAllOrFail(request.productIds());
        }

        if (products.isEmpty()) {
            throw new BadRequestException("No products match the request");
        }

        BigDecimal factor = BigDecimal.ONE.add(
                request.percentage().divide(HUNDRED, 6, RoundingMode.HALF_UP));

        boolean dryRun = request.previewOnly();
        List<BulkPriceUpdateResult.Change> changes = new ArrayList<>();

        for (Product product : products) {
            BigDecimal oldPrice = product.getPrice();
            BigDecimal newPrice = oldPrice.multiply(factor).setScale(2, RoundingMode.HALF_UP);
            if (newPrice.compareTo(MIN_PRICE) < 0) {
                newPrice = MIN_PRICE;
            }

            changes.add(new BulkPriceUpdateResult.Change(
                    product.getId(), product.getName(), oldPrice, newPrice));

            if (!dryRun) {
                product.setPrice(newPrice);
            }
        }

        if (!dryRun) {
            productRepository.saveAll(products);
            log.info("Bulk price update {}% applied to {} products by {}",
                    request.percentage(), products.size(), performedBy);
            eventPublisher.publishEvent(new ProductsChangedEvent(
                    "BULK_PRICE_UPDATE",
                    performedBy,
                    products.stream().map(Product::getId).toList()));
        }

        return new BulkPriceUpdateResult(dryRun, request.percentage(), changes.size(), changes);
    }

    private List<Product> loadAllOrFail(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            throw new BadRequestException("Product IDs list cannot be empty");
        }

        if (productIds.size() > MAX_BULK_SIZE) {
            throw new BadRequestException(
                    "A maximum of " + MAX_BULK_SIZE + " products can be updated at once");
        }

        if (productIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BadRequestException("Product IDs must be positive numbers");
        }

        if (new HashSet<>(productIds).size() != productIds.size()) {
            throw new BadRequestException("Product IDs must not contain duplicates");
        }

        List<Product> products = productRepository.findAllByIdIn(productIds);

        if (products.size() != productIds.size()) {
            Set<Long> found = new HashSet<>();
            products.forEach(p -> found.add(p.getId()));
            List<Long> missing = productIds.stream().filter(id -> !found.contains(id)).toList();
            throw new ResourceNotFoundException("Products not found: " + missing);
        }

        return products;
    }
}
