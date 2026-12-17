package com.armshop.arm.repository.spec;

import java.util.Locale;

final class SearchSupport {

    static final char ESCAPE = '\\';

    private SearchSupport() {
    }

    static String containsPattern(String keyword) {
        String escaped = keyword.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
