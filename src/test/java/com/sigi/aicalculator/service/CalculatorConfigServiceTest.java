package com.sigi.aicalculator.service;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.ApplicationLogLevel;
import com.sigi.aicalculator.model.RuntimeConfiguration;
import com.sigi.aicalculator.validation.OperandValidator;
import com.sigi.aicalculator.validation.SettingsValidator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculatorConfigServiceTest {

    private final RuntimeConfiguration initial = configuration(8, 4, 5);
    private final CalculatorConfigService service = new CalculatorConfigService(initial, new SettingsValidator(), level -> { });

    @Test
    void startsFromSuppliedSettings() {
        assertThat(service.getConfiguration()).isEqualTo(initial);
    }

    @Test
    void returnsFullUpdatedSnapshotAndPreservesOmittedFields() {
        RuntimeConfiguration result = service.updateConfiguration(Map.of("MAX_FRACTION_DIGITS", 2));
        assertThat(result).isEqualTo(configuration(8, 2, 5));
        assertThat(service.getConfiguration()).isSameAs(result);
        assertThat(initial).isEqualTo(configuration(8, 4, 5));
    }

    @Test
    void preservesAllSettingsWhenOneUpdateIsInvalid() {
        RuntimeConfiguration before = service.getConfiguration();
        assertThrows(CalculatorException.class,
                () -> service.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2, "DIVISION_SCALE", -1)));
        assertThat(service.getConfiguration()).isSameAs(before);
    }

    @Test
    void constructorRejectsInvalidInitialSettings() {
        assertThrows(CalculatorException.class,
                () -> new CalculatorConfigService(configuration(0, 0, 0), new SettingsValidator(), level -> { }));
    }

    @Test
    void acceptsAnExplicitNoOpUpdate() {
        assertThat(service.updateConfiguration(Map.of("DIVISION_SCALE", 5))).isEqualTo(initial);
    }

    @Test
    void newInstanceRestoresStartupSettingsRatherThanPreviousInMemoryUpdates() {
        service.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2));
        CalculatorConfigService restarted = new CalculatorConfigService(initial, new SettingsValidator(), level -> { });
        assertThat(restarted.getConfiguration()).isEqualTo(initial);
        assertThat(service.getConfiguration()).isEqualTo(configuration(2, 4, 5));
    }

    @Test
    void updatedSnapshotChangesCalculationBehaviorWithoutMutatingOldSnapshot() {
        CalculatorService calculator = new CalculatorService(new OperandValidator(1200));
        RuntimeConfiguration before = service.getConfiguration();
        service.updateConfiguration(Map.of("DIVISION_SCALE", 2));
        assertThat(calculator.calculate("1", "/", "3", before.calculatorSettings())).isEqualTo("0.33333");
        assertThat(calculator.calculate("1", "/", "3", service.getConfiguration().calculatorSettings())).isEqualTo("0.33");
        service.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 1));
        assertThrows(CalculatorException.class,
                () -> calculator.calculate("12", "+", "0", service.getConfiguration().calculatorSettings()));
    }

    @Test
    void concurrentPartialUpdatesPreserveUnrelatedChanges() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int iteration = 0; iteration < 30; iteration++) {
                CalculatorConfigService concurrent = new CalculatorConfigService(initial, new SettingsValidator(), level -> { });
                CountDownLatch start = new CountDownLatch(1);
                var integers = executor.submit(() -> {
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Test start latch timed out");
                    }
                    return concurrent.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2));
                });
                var fractions = executor.submit(() -> {
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Test start latch timed out");
                    }
                    return concurrent.updateConfiguration(Map.of("MAX_FRACTION_DIGITS", 1));
                });
                start.countDown();
                integers.get(5, TimeUnit.SECONDS);
                fractions.get(5, TimeUnit.SECONDS);
                assertThat(concurrent.getConfiguration()).isEqualTo(configuration(2, 1, 5));
            }
        }
    }

    @Test
    void readsObserveWholeSnapshotsDuringUpdates() throws Exception {
        CalculatorConfigService concurrent = new CalculatorConfigService(configuration(1, 1, 1), new SettingsValidator(), level -> { });
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var writer = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Test start latch timed out");
                }
                for (int value = 1; value <= 100; value++) {
                    concurrent.updateConfiguration(Map.of(
                            "MAX_INTEGER_DIGITS", value, "MAX_FRACTION_DIGITS", value, "DIVISION_SCALE", value));
                }
                return null;
            });
            var reader = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Test start latch timed out");
                }
                for (int iteration = 0; iteration < 1000; iteration++) {
                    CalculatorSettings snapshot = concurrent.getConfiguration().calculatorSettings();
                    assertThat(snapshot.maxIntegerDigits()).isEqualTo(snapshot.maxFractionDigits());
                    assertThat(snapshot.divisionScale()).isEqualTo(snapshot.maxFractionDigits());
                }
                return null;
            });
            start.countDown();
            writer.get(5, TimeUnit.SECONDS);
            reader.get(5, TimeUnit.SECONDS);
        }
    }
    @Test
    void validLogLevelUpdateAppliesImmediatelyAndPreservesNumericSettings() {
        var applied = new java.util.ArrayList<ApplicationLogLevel>();
        var configured = new CalculatorConfigService(initial, new SettingsValidator(), applied::add);
        RuntimeConfiguration result = configured.updateConfiguration(Map.of("LOG_LEVEL", "DEBUG"));
        assertThat(result.calculatorSettings()).isEqualTo(initial.calculatorSettings());
        assertThat(result.logLevel()).isEqualTo(ApplicationLogLevel.DEBUG);
        assertThat(applied).containsExactly(ApplicationLogLevel.INFO, ApplicationLogLevel.DEBUG);
        configured.updateConfiguration(Map.of("MAX_FRACTION_DIGITS", 1));
        assertThat(configured.getConfiguration().logLevel()).isEqualTo(ApplicationLogLevel.DEBUG);
        assertThat(applied).hasSize(2);
    }

    @Test
    void invalidCombinedPatchChangesNeitherLoggerNorNumericSettings() {
        var applied = new java.util.ArrayList<ApplicationLogLevel>();
        var configured = new CalculatorConfigService(initial, new SettingsValidator(), applied::add);
        var before = configured.getConfiguration();
        assertThrows(CalculatorException.class,
                () -> configured.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2, "LOG_LEVEL", "VERBOSE")));
        assertThat(configured.getConfiguration()).isSameAs(before);
        assertThat(applied).containsExactly(ApplicationLogLevel.INFO);
        assertThrows(CalculatorException.class,
                () -> configured.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 0, "LOG_LEVEL", "DEBUG")));
        assertThat(configured.getConfiguration()).isSameAs(before);
        assertThat(applied).containsExactly(ApplicationLogLevel.INFO);
    }

    @Test
    void loggingBackendFailureRestoresOldLevelAndDoesNotPublishCandidate() {
        var actualLevel = new java.util.concurrent.atomic.AtomicReference<ApplicationLogLevel>();
        var applied = new java.util.ArrayList<ApplicationLogLevel>();
        ApplicationLogLevelController backend = level -> {
            actualLevel.set(level);
            applied.add(level);
            if (level == ApplicationLogLevel.DEBUG) {
                throw new IllegalStateException("simulated logging backend failure");
            }
        };
        var configured = new CalculatorConfigService(initial, new SettingsValidator(), backend);
        var before = configured.getConfiguration();
        var failure = assertThrows(IllegalStateException.class,
                () -> configured.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2, "LOG_LEVEL", "DEBUG")));
        assertThat(failure).hasMessageContaining("previous configuration was restored")
                .hasCauseInstanceOf(IllegalStateException.class);
        assertThat(configured.getConfiguration()).isSameAs(before);
        assertThat(actualLevel.get()).isEqualTo(ApplicationLogLevel.INFO);
        assertThat(applied).containsExactly(ApplicationLogLevel.INFO, ApplicationLogLevel.DEBUG, ApplicationLogLevel.INFO);
    }

    @Test
    void failedBackendRecoveryPreservesBothFailureCauses() {
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var configured = new CalculatorConfigService(initial, new SettingsValidator(), level -> {
            if (calls.incrementAndGet() > 1) {
                throw new IllegalStateException("simulated backend failure " + calls.get());
            }
        });
        var before = configured.getConfiguration();
        var failure = assertThrows(IllegalStateException.class,
                () -> configured.updateConfiguration(Map.of("LOG_LEVEL", "DEBUG")));
        assertThat(failure).hasMessageContaining("restoration failed");
        assertThat(failure.getCause().getSuppressed()).hasSize(1);
        assertThat(configured.getConfiguration()).isSameAs(before);
    }

    @Test
    void restartingRestoresTheConfiguredStartupLogLevel() {
        var applied = new java.util.ArrayList<ApplicationLogLevel>();
        var configured = new CalculatorConfigService(initial, new SettingsValidator(), applied::add);
        configured.updateConfiguration(Map.of("LOG_LEVEL", "ERROR"));
        var restarted = new CalculatorConfigService(initial, new SettingsValidator(), applied::add);
        assertThat(restarted.getConfiguration()).isEqualTo(initial);
        assertThat(applied).containsExactly(ApplicationLogLevel.INFO, ApplicationLogLevel.ERROR, ApplicationLogLevel.INFO);
    }

    private static RuntimeConfiguration configuration(int integers, int fractions, int scale) {
        return new RuntimeConfiguration(new CalculatorSettings(integers, fractions, scale), ApplicationLogLevel.INFO);
    }

}
