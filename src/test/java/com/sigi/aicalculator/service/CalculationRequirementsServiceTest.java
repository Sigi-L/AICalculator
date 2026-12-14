package com.sigi.aicalculator.service;

import java.math.BigDecimal;
import java.util.List;

import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.validation.OperandValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculationRequirementsServiceTest {

    @ParameterizedTest
    @CsvSource({
            "6, 3, 1200, -999999.999, 999999.999",
            "6, 0, 1200, -999999, 999999",
            "1, 2, 1200, -9.99, 9.99",
            "6, 3, 1, 0, 9",
            "6, 3, 2, -9, 99",
            "6, 3, 3, -99, 999",
            "2, 3, 4, -99, 99.9",
            "2, 3, 5, -99.9, 99.99",
            "2, 3, 6, -99.99, 99.999",
            "1, 3, 3, -9, 9.9",
            "1, 3, 4, -9.9, 9.99"
    })
    void derivesAttainableBoundsIncludingMinusAndDecimalPointLength(
            int integers, int fractions, int length, String minimum, String maximum) {
        var settings = new CalculatorSettings(integers, fractions, 2);
        var requirements = new CalculationRequirementsService(length).describe(settings);
        assertThat(requirements.minimumOperand()).isEqualTo(minimum);
        assertThat(requirements.maximumOperand()).isEqualTo(maximum);
        assertThat(requirements.maximumIntegerDigits()).isEqualTo(integers);
        assertThat(requirements.maximumFractionDigits()).isEqualTo(fractions);
        assertThat(requirements.maximumOperandLength()).isEqualTo(length);
        var validator = new OperandValidator(length);
        assertThat(validator.validate("left", minimum, settings)).isEmpty();
        assertThat(validator.validate("right", maximum, settings)).isEmpty();
        BigDecimal step = BigDecimal.ONE.scaleByPowerOfTen(-fractions);
        assertThat(validator.validate("left", new BigDecimal(minimum).subtract(step).toPlainString(), settings)).isNotEmpty();
        assertThat(validator.validate("right", new BigDecimal(maximum).add(step).toPlainString(), settings)).isNotEmpty();
    }

    @Test
    void describesTheActualApiContractAndRefreshesForEachSnapshot() {
        var service = new CalculationRequirementsService(1200);
        var first = service.describe(new CalculatorSettings(6, 3, 10));
        assertThat(first.requiredFields()).containsExactly("left", "operation", "right");
        assertThat(first.fieldType()).isEqualTo("string");
        assertThat(first.validOperators()).containsExactly("+", "-", "*", "/");
        assertThat(first.leadingZerosAllowed()).isTrue();
        var second = service.describe(new CalculatorSettings(2, 0, 0));
        assertThat(second.maximumOperand()).isEqualTo("99");
        assertThat(first.maximumOperand()).isEqualTo("999999.999");
        assertThrows(UnsupportedOperationException.class, () -> first.requiredFields().add("extra"));
    }

    @Test
    void supportsMaximumConfiguredDigitLimitsWithoutScientificNotation() {
        var settings = new CalculatorSettings(1000, 100, 100);
        var requirements = new CalculationRequirementsService(1200).describe(settings);
        assertThat(requirements.maximumOperand()).isEqualTo("9".repeat(1000) + "." + "9".repeat(100));
        assertThat(requirements.minimumOperand()).isEqualTo("-" + requirements.maximumOperand());
        assertThat(new OperandValidator(1200).validate("left", requirements.minimumOperand(), settings)).isEmpty();
    }

    @Test
    void rejectsInvalidLengthAndMissingSettings() {
        assertThrows(IllegalArgumentException.class, () -> new CalculationRequirementsService(0));
        assertThrows(NullPointerException.class, () -> new CalculationRequirementsService(10).describe(null));
    }
}
