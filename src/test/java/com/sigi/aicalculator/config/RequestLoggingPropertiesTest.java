package com.sigi.aicalculator.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class RequestLoggingPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class))
            .withUserConfiguration(LoggingConfiguration.class);

    @ParameterizedTest
    @ValueSource(ints = {64, 16384})
    void acceptsConfiguredBoundaryLengths(int length) {
        runner.withPropertyValues("request-logging.max-payload-length=" + length).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RequestLoggingProperties.class).maxPayloadLength()).isEqualTo(length);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "63", "16385", "abc", "1.5"})
    void rejectsInvalidLengths(String value) {
        runner.withPropertyValues("request-logging.max-payload-length=" + value).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("RequestLoggingProperties");
        });
    }

    @Test
    void rejectsMissingLoggingLength() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RequestLoggingProperties.class)
    static class LoggingConfiguration {
    }
}
