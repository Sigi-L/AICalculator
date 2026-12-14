package com.sigi.aicalculator.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.exception.ValidationError;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.validation.OperandValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculatorServiceTest {

    private final CalculatorService calculator = new CalculatorService(new OperandValidator(1200));
    private final CalculatorSettings settings = new CalculatorSettings(9, 4, 4);

    @ParameterizedTest
    @CsvSource({
            "12.50, +, -2, 10.5",
            "0.1, +, 0.2, 0.3",
            "-2, +, -3, -5",
            "2, -, 5, -3",
            "-2, -, -3, 1",
            "1.25, -, 0.25, 1",
            "-2.5, *, -4, 10",
            "-2.5, *, 4, -10",
            "1.2345, *, 1.2345, 1.52399025",
            "5, /, 2, 2.5",
            "-5, /, 2, -2.5",
            "-5, /, -2, 2.5",
            "1, /, 3, 0.3333",
            "2, /, 3, 0.6667",
            "0, +, -0.0000, 0",
            "0, -, 0, 0",
            "-0, *, -123, 0",
            "0, /, 3, 0",
            "1.2300, +, 0, 1.23",
            "999999999, +, 1, 1000000000",
            "999999999, *, 999999999, 999999998000000001"
    })
    void calculatesAndFormatsResults(String left, String operation, String right, String expected) {
        assertThat(calculator.calculate(left, operation, right, settings)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "1, 8, 2, 0.13",
            "-1, 8, 2, -0.13",
            "1, 200, 2, 0.01",
            "-1, 200, 2, -0.01",
            "1, 1000, 2, 0",
            "-1, 1000, 2, 0",
            "5, 2, 0, 3",
            "-5, 2, 0, -3"
    })
    void usesConfiguredDivisionScaleWithHalfUpRounding(String left, String right, int scale, String expected) {
        assertThat(calculator.calculate(left, "/", right, new CalculatorSettings(4, 0, scale)))
                .isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0", "0.0000", "-000.00"})
    void rejectsAllRepresentationsOfDivisionByZero(String right) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> calculator.calculate("1", "/", right, settings));
        assertThat(error.code()).isEqualTo("DIVISION_BY_ZERO");
        assertThat(error.errors()).singleElement().satisfies(detail -> {
            assertThat(detail.field()).isEqualTo("right");
            assertThat(detail.rejectedValue()).isEqualTo(right);
            assertThat(detail.message()).contains("non-zero");
        });
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"ADD", "%", "x", " +", "++"})
    void rejectsMissingAndUnsupportedOperations(String operation) {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> calculator.calculate("1", operation, "2", settings));
        assertThat(error.code()).isEqualTo("VALIDATION_FAILED");
        assertThat(error.errors()).singleElement().satisfies(detail -> {
            assertThat(detail.field()).isEqualTo("operation");
            assertThat(detail.code()).isEqualTo("UNSUPPORTED_OPERATION");
            assertThat(detail.rejectedValue()).isEqualTo(operation);
            assertThat(detail.details()).containsEntry("allowedValues", List.of("+", "-", "*", "/"));
        });
    }

    @Test
    void collectsIndependentErrorsAcrossAllInputFieldsBeforeCalculating() {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> calculator.calculate("1234.123", "%", "1e3", new CalculatorSettings(3, 2, 2)));
        assertThat(error.errors()).extracting(ValidationError::code).containsExactly(
                "MAX_INTEGER_DIGITS_EXCEEDED", "MAX_FRACTION_DIGITS_EXCEEDED",
                "INVALID_NUMBER_FORMAT", "UNSUPPORTED_OPERATION");
        assertThat(error.errors()).extracting(ValidationError::field)
                .containsExactly("left", "left", "right", "operation");
    }

    @Test
    void reportsBothMissingOperands() {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> calculator.calculate(null, "+", null, settings));
        assertThat(error.errors()).extracting(ValidationError::field).containsExactly("left", "right");
        assertThat(error.errors()).extracting(ValidationError::code)
                .containsExactly("OPERAND_REQUIRED", "OPERAND_REQUIRED");
    }

    @Test
    void usesDifferentSettingsOnSuccessiveCallsWithoutRetainingThem() {
        assertThat(calculator.calculate("1", "/", "3", new CalculatorSettings(1, 0, 2))).isEqualTo("0.33");
        assertThat(calculator.calculate("1", "/", "3", new CalculatorSettings(1, 0, 5))).isEqualTo("0.33333");
        assertThat(calculator.calculate("123", "+", "0", new CalculatorSettings(3, 0, 0))).isEqualTo("123");
        assertThatExceptionOfType(CalculatorException.class).isThrownBy(
                () -> calculator.calculate("123", "+", "0", new CalculatorSettings(2, 0, 0)));
    }

    @Test
    void handlesMaximumSupportedInputDigitsAndPlainOutput() {
        CalculatorSettings maximum = new CalculatorSettings(1000, 100, 100);
        String large = "9".repeat(1000);
        assertThat(calculator.calculate(large, "+", "1", maximum)).isEqualTo("1" + "0".repeat(1000));
        String tiny = "0." + "0".repeat(99) + "1";
        assertThat(calculator.calculate(tiny, "*", tiny, maximum)).isEqualTo("0." + "0".repeat(199) + "1");
        assertThat(calculator.calculate("1", "/", "3", maximum)).isEqualTo("0." + "3".repeat(100));
    }

    @Test
    void errorCollectionsCannotBeMutatedAfterCreation() {
        Map<String, Object> details = new HashMap<>();
        details.put("maximum", 2);
        ValidationError detail = new ValidationError("left", "TEST", "Test", "123", details);
        List<ValidationError> errors = new ArrayList<>(List.of(detail));
        CalculatorException error = new CalculatorException("TEST", "Test", errors);
        details.clear();
        errors.clear();
        assertThat(error.errors()).containsExactly(detail);
        assertThat(detail.details()).containsEntry("maximum", 2);
        assertThrows(UnsupportedOperationException.class, () -> error.errors().clear());
        assertThrows(UnsupportedOperationException.class, () -> detail.details().clear());
    }
}
