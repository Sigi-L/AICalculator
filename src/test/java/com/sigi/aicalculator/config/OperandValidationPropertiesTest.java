package com.sigi.aicalculator.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class OperandValidationPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class))
            .withUserConfiguration(InputConfiguration.class);

    @ParameterizedTest
    @ValueSource(ints = {1, 1200})
    void acceptsValidRawLengthBoundaries(int length) {
        contextRunner.withPropertyValues("calculator-input.max-operand-length=" + length)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(OperandValidationProperties.class).maxOperandLength())
                            .isEqualTo(length);
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1201"})
    void rejectsOutOfRangeRawLengthConfiguration(String value) {
        contextRunner.withPropertyValues("calculator-input.max-operand-length=" + value)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(BindValidationException.class)
                            .hasStackTraceContaining("maxOperandLength");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5"})
    void rejectsNonIntegerRawLengthConfiguration(String value) {
        contextRunner.withPropertyValues("calculator-input.max-operand-length=" + value)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(NumberFormatException.class)
                            .hasStackTraceContaining("calculator-input.max-operand-length");
                });
    }

    @Test
    void rejectsMissingRawLengthConfiguration() {
        contextRunner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("maxOperandLength");
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(OperandValidationProperties.class)
    static class InputConfiguration {
    }
}
