package com.armshop.arm.dto;

import java.util.List;

public record ProductImportResult(
        boolean dryRun,
        boolean applied,
        int totalRows,
        int validRows,
        int toCreate,
        int toUpdate,
        List<RowError> errors) {

    public record RowError(int row, String message) {
    }
}
