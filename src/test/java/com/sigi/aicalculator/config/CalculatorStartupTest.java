package com.sigi.aicalculator.config;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.ApplicationLogLevel;
import com.sigi.aicalculator.service.CalculatorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "calculator.max-integer-digits=7",
        "calculator.max-fraction-digits=3",
        "calculator.division-scale=4",
        "calculator-input.max-operand-length=1200", "calculator.log-level=INFO"
})
class CalculatorStartupTest {

    @Autowired
    private CalculatorProperties properties;

    @Autowired
    private CalculatorSettings settings;

    @Autowired
    private CalculatorService calculator;

    @Test
    void loadsExplicitTestSettingsIndependentlyOfApplicationDefaults() {
        assertThat(properties).isEqualTo(new CalculatorProperties(7, 3, 4, ApplicationLogLevel.INFO));
        assertThat(settings).isEqualTo(new CalculatorSettings(7, 3, 4));
    }

    @Test
    void passesStartupDivisionScaleToCalculator() {
        assertThat(calculator.calculate("1", "/", "3", settings)).isEqualTo("0.3333");
    }

    @Test
    void passesStartupDigitLimitsToCalculator() {
        CalculatorException error = assertThrows(CalculatorException.class,
                () -> calculator.calculate("12345678", "+", "0.1234", settings));
        assertThat(error.errors()).satisfiesExactly(
                integerError -> assertThat(integerError.details()).containsEntry("maximum", 7),
                fractionError -> assertThat(fractionError.details()).containsEntry("maximum", 3));
    }
}
