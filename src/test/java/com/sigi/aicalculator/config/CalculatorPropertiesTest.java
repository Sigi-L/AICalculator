package com.sigi.aicalculator.config;

import java.util.Map;
import com.sigi.aicalculator.model.ApplicationLogLevel;
import com.sigi.aicalculator.service.ApplicationLogLevelController;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class CalculatorPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class))
            .withUserConfiguration(CalculatorConfiguration.class)
            .withBean(ApplicationLogLevelController.class, () -> level -> { })
            .withPropertyValues("calculator-input.max-operand-length=1200");

    @ParameterizedTest
    @CsvSource({"1, 0, 0", "1000, 100, 100", "12, 6, 10"})
    void acceptsValidSettingsIncludingBoundaries(int integerDigits, int fractionDigits, int divisionScale) {
        contextRunner.withPropertyValues(
                "calculator.max-integer-digits=" + integerDigits,
                "calculator.max-fraction-digits=" + fractionDigits,
                "calculator.division-scale=" + divisionScale,
                "calculator.log-level=INFO")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(CalculatorProperties.class))
                            .isEqualTo(new CalculatorProperties(integerDigits, fractionDigits, divisionScale, ApplicationLogLevel.INFO));
                });
    }

    @ParameterizedTest
    @CsvSource({
            "max-integer-digits, 0, maxIntegerDigits",
            "max-integer-digits, 1001, maxIntegerDigits",
            "max-fraction-digits, -1, maxFractionDigits",
            "max-fraction-digits, 101, maxFractionDigits",
            "division-scale, -1, divisionScale",
            "division-scale, 101, divisionScale"
    })
    void rejectsOutOfRangeSettings(String property, String value, String field) {
        withDefaultsExcept(property)
                .withPropertyValues("calculator." + property + "=" + value)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(BindValidationException.class)
                            .hasStackTraceContaining(field);
                });
    }

    @ParameterizedTest
    @CsvSource({
            "max-integer-digits, maxIntegerDigits",
            "max-fraction-digits, maxFractionDigits",
            "division-scale, divisionScale",
            "log-level, logLevel"
    })
    void rejectsMissingSettings(String property, String field) {
        withDefaultsExcept(property).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(BindValidationException.class)
                    .hasStackTraceContaining(field);
        });
    }

    @ParameterizedTest
    @CsvSource({"abc", "1.5"})
    void rejectsNonIntegerSettings(String value) {
        withDefaultsExcept("max-integer-digits")
                .withPropertyValues("calculator.max-integer-digits=" + value)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("calculator.max-integer-digits");
                });
    }

    @Test
    void rejectsUnknownCalculatorSettings() {
        withDefaultsExcept("")
                .withPropertyValues("calculator.max-interger-digits=12")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("calculator.max-interger-digits");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEBUG", "INFO", "WARN", "ERROR"})
    void bindsSupportedStartupLogLevels(String level) {
        withDefaultsExcept("log-level").withPropertyValues("calculator.log-level=" + level).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(CalculatorProperties.class).logLevel().name()).isEqualTo(level);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"TRACE", "OFF", "VERBOSE"})
    void rejectsUnsupportedStartupLogLevels(String level) {
        withDefaultsExcept("log-level").withPropertyValues("calculator.log-level=" + level).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("calculator.log-level");
        });
    }

    private ApplicationContextRunner withDefaultsExcept(String excludedProperty) {
        ApplicationContextRunner runner = contextRunner;
        for (var entry : Map.of(
                "max-integer-digits", "12",
                "max-fraction-digits", "6",
                "division-scale", "10",
                "log-level", "INFO").entrySet()) {
            if (!entry.getKey().equals(excludedProperty)) {
                runner = runner.withPropertyValues("calculator." + entry.getKey() + "=" + entry.getValue());
            }
        }
        return runner;
    }
}
