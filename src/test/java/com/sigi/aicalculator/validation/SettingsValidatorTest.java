package com.sigi.aicalculator.validation;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.exception.ValidationError;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.ApplicationLogLevel;
import com.sigi.aicalculator.model.RuntimeConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SettingsValidatorTest {

    private final SettingsValidator validator = new SettingsValidator();
    private final RuntimeConfiguration initial = new RuntimeConfiguration(new CalculatorSettings(8, 4, 5), ApplicationLogLevel.INFO);

    @ParameterizedTest
    @CsvSource({
            "MAX_INTEGER_DIGITS, 1, 1, 4, 5",
            "MAX_INTEGER_DIGITS, 1000, 1000, 4, 5",
            "MAX_FRACTION_DIGITS, 0, 8, 0, 5",
            "MAX_FRACTION_DIGITS, 100, 8, 100, 5",
            "DIVISION_SCALE, 0, 8, 4, 0",
            "DIVISION_SCALE, 100, 8, 4, 100"
    })
    void mergesPartialUpdatesAtAllowedBoundaries(String field, int value, int integers, int fractions, int scale) {
        assertThat(validator.mergeAndValidate(initial, Map.of(field, value)).calculatorSettings())
                .isEqualTo(new CalculatorSettings(integers, fractions, scale));
    }

    @ParameterizedTest
    @CsvSource({
            "MAX_INTEGER_DIGITS, 0, 1, 1000",
            "MAX_INTEGER_DIGITS, 1001, 1, 1000",
            "MAX_FRACTION_DIGITS, -1, 0, 100",
            "MAX_FRACTION_DIGITS, 101, 0, 100",
            "DIVISION_SCALE, -1, 0, 100",
            "DIVISION_SCALE, 101, 0, 100"
    })
    void reportsFieldAndAllowedRange(String field, int value, int minimum, int maximum) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Map.of(field, value)));
        assertThat(error.errors()).singleElement().satisfies(detail -> {
            assertThat(detail.field()).isEqualTo(field);
            assertThat(detail.code()).isEqualTo("CONFIG_OUT_OF_RANGE");
            assertThat(detail.rejectedValue()).isEqualTo(String.valueOf(value));
            assertThat(detail.details()).containsEntry("minimum", minimum).containsEntry("maximum", maximum);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"MAX_INTEGER_DIGITS", "MAX_FRACTION_DIGITS", "DIVISION_SCALE"})
    void distinguishesExplicitNullFromOmittedField(String field) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Collections.singletonMap(field, null)));
        assertThat(error.errors()).singleElement().satisfies(detail -> {
            assertThat(detail.field()).isEqualTo(field);
            assertThat(detail.code()).isEqualTo("CONFIG_VALUE_REQUIRED");
            assertThat(detail.message()).contains("omit");
        });
    }

    @ParameterizedTest
    @MethodSource("nonIntegerValues")
    void rejectsTypeCoercion(Object value) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Map.of("DIVISION_SCALE", value)));
        assertThat(error.errors()).extracting(ValidationError::code).containsExactly("INVALID_CONFIG_TYPE");
    }

    static Stream<Arguments> nonIntegerValues() {
        return Stream.of("2", 2.0, 2.0f, new BigDecimal("2.0"), true, List.of(2), Map.of("value", 2))
                .map(Arguments::of);
    }

    @ParameterizedTest
    @ValueSource(strings = {"max_integer_digits", "MAX_OPERAND_LENGTH", "unknown"})
    void reportsUnknownFieldsWithSupportedNames(String field) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Map.of(field, 2)));
        assertThat(error.errors()).singleElement().satisfies(detail -> {
            assertThat(detail.field()).isEqualTo(field);
            assertThat(detail.code()).isEqualTo("UNKNOWN_SETTING");
            assertThat(detail.details()).containsEntry("allowedValues",
                    List.of("MAX_INTEGER_DIGITS", "MAX_FRACTION_DIGITS", "DIVISION_SCALE", "LOG_LEVEL"));
        });
    }

    @Test
    void rejectsEmptyAndMissingUpdates() {
        for (Map<String, ?> updates : java.util.Arrays.<Map<String, ?>>asList(Map.of(), null)) {
            CalculatorException error = assertThrows(CalculatorException.class,
                    () -> validator.mergeAndValidate(initial, updates));
            assertThat(error.errors()).extracting(ValidationError::code).containsExactly("EMPTY_CONFIG_UPDATE");
        }
    }

    @Test
    void reportsIndependentErrorsTogether() {
        Map<String, Object> updates = new LinkedHashMap<>();
        updates.put("unknown", 1);
        updates.put("MAX_INTEGER_DIGITS", null);
        updates.put("MAX_FRACTION_DIGITS", "2");
        updates.put("DIVISION_SCALE", -1);
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, updates));
        assertThat(error.errors()).extracting(ValidationError::code)
                .containsExactly("UNKNOWN_SETTING", "CONFIG_VALUE_REQUIRED", "INVALID_CONFIG_TYPE", "CONFIG_OUT_OF_RANGE");
    }

    @Test
    void acceptsIntegralRepresentationsWithoutOverflow() {
        assertThat(validator.mergeAndValidate(initial, Map.of(
                "MAX_INTEGER_DIGITS", 10L, "MAX_FRACTION_DIGITS", BigInteger.valueOf(2), "DIVISION_SCALE", (short) 3)).calculatorSettings())
                .isEqualTo(new CalculatorSettings(10, 2, 3));
    }

    @Test
    void rejectsHugeIntegersBeforeNarrowing() {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Map.of("DIVISION_SCALE", new BigInteger("9".repeat(40)))));
        assertThat(error.errors()).extracting(ValidationError::code).containsExactly("CONFIG_OUT_OF_RANGE");
    }
    @ParameterizedTest
    @ValueSource(strings = {"DEBUG", "INFO", "WARN", "ERROR"})
    void acceptsSupportedLogLevelsWithoutChangingNumericSettings(String value) {
        RuntimeConfiguration result = validator.mergeAndValidate(initial, Map.of("LOG_LEVEL", value));
        assertThat(result.logLevel().name()).isEqualTo(value);
        assertThat(result.calculatorSettings()).isEqualTo(initial.calculatorSettings());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "debug", " DEBUG", "INFO ", "TRACE", "OFF", "VERBOSE"})
    void rejectsInvalidLogLevelsWithAllowedValues(String value) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Map.of("LOG_LEVEL", value)));
        assertThat(error.errors()).singleElement().satisfies(detail -> {
            assertThat(detail.field()).isEqualTo("LOG_LEVEL");
            assertThat(detail.code()).isEqualTo("INVALID_LOG_LEVEL");
            assertThat(detail.details()).containsEntry("allowedValues", List.of("DEBUG", "INFO", "WARN", "ERROR"));
        });
    }

    @ParameterizedTest
    @MethodSource("nonLogLevelValues")
    void rejectsNonStringLogLevels(Object value) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Map.of("LOG_LEVEL", value)));
        assertThat(error.errors()).singleElement().satisfies(detail -> {
            assertThat(detail.code()).isEqualTo("INVALID_CONFIG_TYPE");
            assertThat(detail.details()).containsEntry("expectedType", "string");
        });
    }

    static Stream<Arguments> nonLogLevelValues() {
        return Stream.of(1, true, List.of("DEBUG"), Map.of("level", "DEBUG")).map(Arguments::of);
    }

    @Test
    void rejectsExplicitNullLogLevelAndAggregatesIndependentErrors() {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Collections.singletonMap("LOG_LEVEL", null)));
        assertThat(error.errors()).extracting(ValidationError::code).containsExactly("CONFIG_VALUE_REQUIRED");
        error = assertThrows(CalculatorException.class,
                () -> validator.mergeAndValidate(initial, Map.of("MAX_INTEGER_DIGITS", 0, "LOG_LEVEL", "VERBOSE")));
        assertThat(error.errors()).extracting(ValidationError::code)
                .containsExactly("CONFIG_OUT_OF_RANGE", "INVALID_LOG_LEVEL");
    }

}
