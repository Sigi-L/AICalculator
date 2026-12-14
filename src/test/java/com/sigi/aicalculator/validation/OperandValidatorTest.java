package com.sigi.aicalculator.validation;

import java.util.List;
import java.util.Map;

import com.sigi.aicalculator.exception.ValidationError;
import com.sigi.aicalculator.model.CalculatorSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class OperandValidatorTest {

    private final OperandValidator validator = new OperandValidator(1200);
    private final CalculatorSettings settings = new CalculatorSettings(3, 2, 4);

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0", "0.00", "-0.00", "999.99", "-999.99", "000012.50", "000", "1"})
    void acceptsValidOperandsAtOrBelowDigitLimits(String operand) {
        assertThat(validator.validate("left", operand, settings)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rejectsMissingOrEmptyOperands(String operand) {
        assertThat(validator.validate("left", operand, settings))
                .extracting(ValidationError::code).containsExactly("OPERAND_REQUIRED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1e3", "1E3", "1,5", "+1", ".5", "5.", " 1", "1 ", " ",
            "--1", "1_000", "NaN", "Infinity", "١", "１", "1\n", "1\t2", "-", "1.2.3"})
    void rejectsInvalidNumberFormats(String operand) {
        assertThat(validator.validate("right", operand, settings))
                .extracting(ValidationError::code).containsExactly("INVALID_NUMBER_FORMAT");
    }

    @Test
    void reportsActualAndMaximumIntegerDigits() {
        List<ValidationError> errors = validator.validate("left", "-0001000", settings);
        assertThat(errors).singleElement().satisfies(error -> {
            assertThat(error.field()).isEqualTo("left");
            assertThat(error.code()).isEqualTo("MAX_INTEGER_DIGITS_EXCEEDED");
            assertThat(error.rejectedValue()).isEqualTo("-0001000");
            assertThat(error.details()).containsExactlyInAnyOrderEntriesOf(Map.of("actual", 4, "maximum", 3));
            assertThat(error.message()).contains("3");
        });
    }

    @Test
    void countsTrailingFractionalZerosBeforeNormalization() {
        assertThat(validator.validate("left", "1.000", settings)).singleElement().satisfies(error -> {
            assertThat(error.code()).isEqualTo("MAX_FRACTION_DIGITS_EXCEEDED");
            assertThat(error.details()).containsEntry("actual", 3).containsEntry("maximum", 2);
        });
    }

    @Test
    void reportsBothDigitLimitErrorsForOneOperand() {
        assertThat(validator.validate("right", "1000.001", settings))
                .extracting(ValidationError::code)
                .containsExactly("MAX_INTEGER_DIGITS_EXCEEDED", "MAX_FRACTION_DIGITS_EXCEEDED");
    }

    @Test
    void supportsZeroAllowedFractionalDigits() {
        CalculatorSettings integerOnly = new CalculatorSettings(1, 0, 0);
        assertThat(validator.validate("left", "0", integerOnly)).isEmpty();
        assertThat(validator.validate("left", "0.0", integerOnly))
                .extracting(ValidationError::code).containsExactly("MAX_FRACTION_DIGITS_EXCEEDED");
    }

    @Test
    void acceptsAgreedMaximumRawLengthIncludingLeadingZeros() {
        assertThat(validator.validate("left", "0".repeat(1199) + "1", settings)).isEmpty();
    }

    @Test
    void rejectsOversizedInputBeforeCheckingFormatWithoutCopyingItIntoError() {
        assertThat(validator.validate("left", "x".repeat(1201), settings)).singleElement().satisfies(error -> {
            assertThat(error.code()).isEqualTo("OPERAND_TOO_LONG");
            assertThat(error.rejectedValue()).isNull();
            assertThat(error.details()).containsEntry("actual", 1201).containsEntry("maximum", 1200);
        });
    }

    @Test
    void rawLengthIncludesMinusAndDecimalPoint() {
        String operand = "-" + "0".repeat(1197) + ".1";
        assertThat(operand).hasSize(1200);
        assertThat(validator.validate("right", operand, settings)).isEmpty();
        assertThat(validator.validate("right", "0" + operand, settings))
                .extracting(ValidationError::code).containsExactly("OPERAND_TOO_LONG");
    }

    @Test
    void usesExplicitRawLengthConfiguration() {
        OperandValidator shortInputValidator = new OperandValidator(3);
        assertThat(shortInputValidator.validate("left", "123", settings)).isEmpty();
        assertThat(shortInputValidator.validate("left", "0001", settings))
                .singleElement().satisfies(error ->
                        assertThat(error.details()).containsEntry("actual", 4).containsEntry("maximum", 3));
    }

    @Test
    void rejectsInvalidRawLengthConfiguration() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new OperandValidator(0));
    }

    @Test
    void usesSuppliedSettingsInsteadOfApplicationDefaults() {
        assertThat(validator.validate("left", "12.34", new CalculatorSettings(2, 2, 1))).isEmpty();
        assertThat(validator.validate("left", "12.34", new CalculatorSettings(1, 1, 1)))
                .extracting(ValidationError::code)
                .containsExactly("MAX_INTEGER_DIGITS_EXCEEDED", "MAX_FRACTION_DIGITS_EXCEEDED");
    }
}
