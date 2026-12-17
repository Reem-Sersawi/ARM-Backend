package com.armshop.arm.validation;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import com.armshop.arm.dto.RegisterRequest;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OneOfValidatorTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static RegisterRequest request(String language, String theme, String currency) {
        return new RegisterRequest("Ali Test", "ali@test.local", "password123", null,
                language, theme, currency);
    }

    @Test
    void acceptsAllowedValuesAndNulls() {
        assertTrue(validator.validate(request("ar", "dark", "ils")).isEmpty());
        assertTrue(validator.validate(request(null, null, null)).isEmpty());
    }

    @Test
    void rejectsValuesOutsideTheList() {
        assertEquals(3, validator.validate(request("fr", "blue", "GBP")).size());
    }
}
