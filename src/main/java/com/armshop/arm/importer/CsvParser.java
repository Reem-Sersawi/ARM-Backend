package com.armshop.arm.importer;

import com.armshop.arm.exception.BadRequestException;

import java.util.ArrayList;
import java.util.List;

public final class CsvParser {

    private CsvParser() {
    }

    public static List<List<String>> parse(String content) {
        List<List<String>> rows = new ArrayList<>();
        if (content == null || content.isEmpty()) {
            return rows;
        }

        String text = content.startsWith("\uFEFF") ? content.substring(1) : content;

        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int i = 0;

        while (i < text.length()) {
            char c = text.charAt(i);

            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i += 2;
                        continue;
                    }
                    inQuotes = false;
                } else {
                    field.append(c);
                }
                i++;
                continue;
            }

            switch (c) {
                case '"' -> {
                    if (field.length() > 0) {
                        throw new BadRequestException(
                                "Malformed CSV: unexpected quote in line " + (rows.size() + 1));
                    }
                    inQuotes = true;
                }
                case ',' -> {
                    row.add(field.toString());
                    field.setLength(0);
                }
                case '\r' -> {
                    if (i + 1 >= text.length() || text.charAt(i + 1) != '\n') {
                        endRow(rows, row, field);
                        row = new ArrayList<>();
                    }
                }
                case '\n' -> {
                    endRow(rows, row, field);
                    row = new ArrayList<>();
                }
                default -> field.append(c);
            }
            i++;
        }

        if (inQuotes) {
            throw new BadRequestException("Malformed CSV: a quoted field is not closed");
        }

        endRow(rows, row, field);
        return rows;
    }

    private static void endRow(List<List<String>> rows, List<String> row, StringBuilder field) {
        row.add(field.toString());
        field.setLength(0);

        boolean blank = row.stream().allMatch(value -> value.isBlank());
        if (!blank) {
            rows.add(row);
        }
    }
}
