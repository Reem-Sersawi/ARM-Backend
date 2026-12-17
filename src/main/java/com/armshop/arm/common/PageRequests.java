package com.armshop.arm.common;

import com.armshop.arm.exception.BadRequestException;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class PageRequests {

    public static final int MAX_PAGE_SIZE = 100;

    private PageRequests() {
    }

    public static PageRequest of(
            int page,
            int size,
            String sortBy,
            String direction,
            Set<String> allowedSortFields) {

        if (page < 0) {
            throw new BadRequestException("Page cannot be negative");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException(
                    "Page size must be between 1 and " + MAX_PAGE_SIZE);
        }

        if (sortBy == null || !allowedSortFields.contains(sortBy)) {
            throw new BadRequestException(
                    "Invalid sort field. Allowed: " + String.join(", ", allowedSortFields));
        }

        Sort.Direction sortDirection;
        if ("ASC".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.ASC;
        } else if ("DESC".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.DESC;
        } else {
            throw new BadRequestException("Sort direction must be ASC or DESC");
        }

        return PageRequest.of(page, size, Sort.by(sortDirection, sortBy));
    }

    public static String normalizeKeyword(String keyword) {
        return keyword == null || keyword.isBlank() ? null : keyword.trim();
    }
}
