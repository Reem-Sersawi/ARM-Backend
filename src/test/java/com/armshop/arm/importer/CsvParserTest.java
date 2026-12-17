package com.armshop.arm.importer;

import com.armshop.arm.exception.BadRequestException;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvParserTest {

    @Test
    void parsesQuotedFieldsEscapedQuotesAndWindowsLineEndings() {
        String csv = "\uFEFFname,description,price\r\n"
                + "\"Casio, Classic\",\"Says \"\"hi\"\"\",49.99\r\n"
                + "\r\n"
                + "Seiko,\"two\nlines\",120\n";

        List<List<String>> rows = CsvParser.parse(csv);

        assertEquals(3, rows.size());
        assertEquals(List.of("name", "description", "price"), rows.get(0));
        assertEquals(List.of("Casio, Classic", "Says \"hi\"", "49.99"), rows.get(1));
        assertEquals("two\nlines", rows.get(2).get(1));
    }

    @Test
    void rejectsUnclosedQuote() {
        assertThrows(BadRequestException.class, () -> CsvParser.parse("name\n\"open"));
    }

    @Test
    void emptyContentGivesNoRows() {
        assertTrue(CsvParser.parse("").isEmpty());
    }
}
