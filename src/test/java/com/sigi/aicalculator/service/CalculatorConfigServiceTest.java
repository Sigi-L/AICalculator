package com.sigi.aicalculator.service;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.validation.OperandValidator;
import com.sigi.aicalculator.validation.SettingsValidator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculatorConfigServiceTest {

    private final CalculatorSettings initial = new CalculatorSettings(8, 4, 5);
    private final CalculatorConfigService service = new CalculatorConfigService(initial, new SettingsValidator());

    @Test
    void startsFromSuppliedSettings() {
        assertThat(service.getSettings()).isEqualTo(initial);
    }

    @Test
    void returnsFullUpdatedSnapshotAndPreservesOmittedFields() {
        CalculatorSettings result = service.updateSettings(Map.of("MAX_FRACTION_DIGITS", 2));
        assertThat(result).isEqualTo(new CalculatorSettings(8, 2, 5));
        assertThat(service.getSettings()).isSameAs(result);
        assertThat(initial).isEqualTo(new CalculatorSettings(8, 4, 5));
    }

    @Test
    void preservesAllSettingsWhenOneUpdateIsInvalid() {
        CalculatorSettings before = service.getSettings();
        assertThrows(CalculatorException.class,
                () -> service.updateSettings(Map.of("MAX_INTEGER_DIGITS", 2, "DIVISION_SCALE", -1)));
        assertThat(service.getSettings()).isSameAs(before);
    }

    @Test
    void constructorRejectsInvalidInitialSettings() {
        assertThrows(CalculatorException.class,
                () -> new CalculatorConfigService(new CalculatorSettings(0, 0, 0), new SettingsValidator()));
    }

    @Test
    void acceptsAnExplicitNoOpUpdate() {
        assertThat(service.updateSettings(Map.of("DIVISION_SCALE", 5))).isEqualTo(initial);
    }

    @Test
    void newInstanceRestoresStartupSettingsRatherThanPreviousInMemoryUpdates() {
        service.updateSettings(Map.of("MAX_INTEGER_DIGITS", 2));
        CalculatorConfigService restarted = new CalculatorConfigService(initial, new SettingsValidator());
        assertThat(restarted.getSettings()).isEqualTo(initial);
        assertThat(service.getSettings()).isEqualTo(new CalculatorSettings(2, 4, 5));
    }

    @Test
    void updatedSnapshotChangesCalculationBehaviorWithoutMutatingOldSnapshot() {
        CalculatorService calculator = new CalculatorService(new OperandValidator(1200));
        CalculatorSettings before = service.getSettings();
        service.updateSettings(Map.of("DIVISION_SCALE", 2));
        assertThat(calculator.calculate("1", "/", "3", before)).isEqualTo("0.33333");
        assertThat(calculator.calculate("1", "/", "3", service.getSettings())).isEqualTo("0.33");
        service.updateSettings(Map.of("MAX_INTEGER_DIGITS", 1));
        assertThrows(CalculatorException.class,
                () -> calculator.calculate("12", "+", "0", service.getSettings()));
    }

    @Test
    void concurrentPartialUpdatesPreserveUnrelatedChanges() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int iteration = 0; iteration < 30; iteration++) {
                CalculatorConfigService concurrent = new CalculatorConfigService(initial, new SettingsValidator());
                CountDownLatch start = new CountDownLatch(1);
                var integers = executor.submit(() -> {
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Test start latch timed out");
                    }
                    return concurrent.updateSettings(Map.of("MAX_INTEGER_DIGITS", 2));
                });
                var fractions = executor.submit(() -> {
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Test start latch timed out");
                    }
                    return concurrent.updateSettings(Map.of("MAX_FRACTION_DIGITS", 1));
                });
                start.countDown();
                integers.get(5, TimeUnit.SECONDS);
                fractions.get(5, TimeUnit.SECONDS);
                assertThat(concurrent.getSettings()).isEqualTo(new CalculatorSettings(2, 1, 5));
            }
        }
    }

    @Test
    void readsObserveWholeSnapshotsDuringUpdates() throws Exception {
        CalculatorConfigService concurrent = new CalculatorConfigService(new CalculatorSettings(1, 1, 1), new SettingsValidator());
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var writer = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Test start latch timed out");
                }
                for (int value = 1; value <= 100; value++) {
                    concurrent.updateSettings(Map.of(
                            "MAX_INTEGER_DIGITS", value, "MAX_FRACTION_DIGITS", value, "DIVISION_SCALE", value));
                }
                return null;
            });
            var reader = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Test start latch timed out");
                }
                for (int iteration = 0; iteration < 1000; iteration++) {
                    CalculatorSettings snapshot = concurrent.getSettings();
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
}
