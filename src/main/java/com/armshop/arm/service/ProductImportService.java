package com.armshop.arm.service;

import com.armshop.arm.dto.ProductImportResult;
import com.armshop.arm.event.ProductsChangedEvent;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.importer.CsvParser;
import com.armshop.arm.model.Category;
import com.armshop.arm.model.Product;
import com.armshop.arm.repository.CategoryRepository;
import com.armshop.arm.repository.ProductRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class ProductImportService {

    private static final Logger log = LoggerFactory.getLogger(ProductImportService.class);

    static final int MAX_ROWS = 500;
    private static final List<String> REQUIRED_COLUMNS =
            List.of("name", "price", "stockquantity", "category");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ApplicationEventPublisher eventPublisher;

    public ProductImportService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            ApplicationEventPublisher eventPublisher) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ProductImportResult importCsv(MultipartFile file, boolean dryRun, String performedBy) {

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("CSV file is required");
        }

        String filename = file.getOriginalFilename();
        if (filename != null && !filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new BadRequestException("Only .csv files are accepted");
        }

        String content;
        try {
            content = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new BadRequestException("Could not read the uploaded file");
        }

        return importContent(content, dryRun, performedBy);
    }

    @Transactional
    public ProductImportResult importContent(String content, boolean dryRun, String performedBy) {

        List<List<String>> rows = CsvParser.parse(content);

        if (rows.isEmpty()) {
            throw new BadRequestException("CSV file is empty");
        }

        Map<String, Integer> columns = readHeader(rows.get(0));
        List<List<String>> dataRows = rows.subList(1, rows.size());

        if (dataRows.isEmpty()) {
            throw new BadRequestException("CSV file has no data rows");
        }
        if (dataRows.size() > MAX_ROWS) {
            throw new BadRequestException("A maximum of " + MAX_ROWS + " rows can be imported at once");
        }

        List<ProductImportResult.RowError> errors = new ArrayList<>();
        List<RowPlan> plans = new ArrayList<>();
        Set<String> namesInFile = new HashSet<>();
        Map<String, Optional<Category>> categoryCache = new HashMap<>();
        int toCreate = 0;
        int toUpdate = 0;

        for (int i = 0; i < dataRows.size(); i++) {
            int rowNumber = i + 2;
            List<String> row = dataRows.get(i);

            try {
                String name = required(row, columns, "name");
                if (name.length() > 200) {
                    throw new BadRequestException("name cannot exceed 200 characters");
                }

                String nameKey = name.toLowerCase(Locale.ROOT);
                if (!namesInFile.add(nameKey)) {
                    throw new BadRequestException("duplicate product name in file: " + name);
                }

                BigDecimal price = parsePrice(required(row, columns, "price"));
                int stock = parseStock(required(row, columns, "stockquantity"));

                String categoryValue = required(row, columns, "category");
                Category category = categoryCache
                        .computeIfAbsent(categoryValue.toLowerCase(Locale.ROOT),
                                key -> findCategory(categoryValue))
                        .orElseThrow(() -> new BadRequestException(
                                "category not found: " + categoryValue));

                String description = optional(row, columns, "description");
                String imageUrl = optional(row, columns, "imageurl");
                if (imageUrl != null && imageUrl.length() > 500) {
                    throw new BadRequestException("imageUrl cannot exceed 500 characters");
                }
                Boolean active = parseBoolean(optional(row, columns, "active"));

                List<Product> existing = productRepository.findByNameIgnoreCase(name);
                if (existing.size() > 1) {
                    throw new BadRequestException(
                            "more than one existing product is named '" + name + "'");
                }

                Product target = existing.isEmpty() ? null : existing.get(0);
                if (target == null) {
                    toCreate++;
                } else {
                    toUpdate++;
                }

                plans.add(new RowPlan(target, name, price, stock, category,
                        description, imageUrl, active));

            } catch (BadRequestException ex) {
                errors.add(new ProductImportResult.RowError(rowNumber, ex.getMessage()));
            }
        }

        boolean apply = !dryRun && errors.isEmpty();

        if (apply) {
            List<Product> products = plans.stream().map(RowPlan::applyTo).toList();
            List<Product> saved = productRepository.saveAll(products);
            log.info("CSV import by {}: {} created, {} updated", performedBy, toCreate, toUpdate);
            eventPublisher.publishEvent(new ProductsChangedEvent(
                    "CSV_IMPORT",
                    performedBy,
                    saved.stream().map(Product::getId).toList()));
        }

        return new ProductImportResult(
                dryRun, apply, dataRows.size(), plans.size(), toCreate, toUpdate, errors);
    }

    private record RowPlan(
            Product existing,
            String name,
            BigDecimal price,
            int stock,
            Category category,
            String description,
            String imageUrl,
            Boolean active) {

        Product applyTo() {
            Product product = existing != null ? existing : new Product();
            product.setName(name);
            product.setPrice(price);
            product.setStockQuantity(stock);
            product.setCategory(category);
            if (description != null) {
                product.setDescription(description);
            }
            if (imageUrl != null) {
                product.setImageUrl(imageUrl);
            }
            if (active != null) {
                product.setActive(active);
            } else if (existing == null) {
                product.setActive(true);
            }
            return product;
        }
    }

    private Map<String, Integer> readHeader(List<String> header) {
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            String key = header.get(i).trim().toLowerCase(Locale.ROOT).replace("_", "");
            columns.put(key, i);
        }

        List<String> missing = REQUIRED_COLUMNS.stream()
                .filter(column -> !columns.containsKey(column))
                .toList();
        if (!missing.isEmpty()) {
            throw new BadRequestException("CSV header is missing required columns: " + missing
                    + ". Expected: name, price, stockQuantity, category"
                    + " (optional: description, imageUrl, active)");
        }
        return columns;
    }

    private Optional<Category> findCategory(String value) {
        if (value.chars().allMatch(Character::isDigit)) {
            return categoryRepository.findById(Long.parseLong(value));
        }
        return categoryRepository.findByNameIgnoreCase(value);
    }

    private static String required(List<String> row, Map<String, Integer> columns, String column) {
        String value = optional(row, columns, column);
        if (value == null) {
            throw new BadRequestException(column + " is required");
        }
        return value;
    }

    private static String optional(List<String> row, Map<String, Integer> columns, String column) {
        Integer index = columns.get(column);
        if (index == null || index >= row.size()) {
            return null;
        }
        String value = row.get(index).trim();
        return value.isEmpty() ? null : value;
    }

    private static BigDecimal parsePrice(String value) {
        try {
            BigDecimal price = new BigDecimal(value);
            if (price.compareTo(new BigDecimal("0.01")) < 0) {
                throw new BadRequestException("price must be greater than zero");
            }
            if (price.scale() > 2) {
                throw new BadRequestException("price can have at most 2 decimal places");
            }
            return price.setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException ex) {
            throw new BadRequestException("price is not a valid number: " + value);
        }
    }

    private static int parseStock(String value) {
        try {
            int stock = Integer.parseInt(value);
            if (stock < 0) {
                throw new BadRequestException("stockQuantity cannot be negative");
            }
            return stock;
        } catch (NumberFormatException ex) {
            throw new BadRequestException("stockQuantity must be a whole number: " + value);
        }
    }

    private static Boolean parseBoolean(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "yes", "1" -> Boolean.TRUE;
            case "false", "no", "0" -> Boolean.FALSE;
            default -> throw new BadRequestException("active must be true or false");
        };
    }
}
