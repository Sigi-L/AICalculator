package com.sigi.aicalculator.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.exception.ValidationError;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.Operation;
import com.sigi.aicalculator.validation.OperandValidator;

public final class CalculatorService {

    private final OperandValidator operandValidator;

    public CalculatorService(OperandValidator operandValidator) {
        this.operandValidator = Objects.requireNonNull(operandValidator);
    }

    public String calculate(String left, String operation, String right, CalculatorSettings settings) {
        Objects.requireNonNull(settings, "Calculator settings must be supplied");
        List<ValidationError> errors = new ArrayList<>();
        errors.addAll(operandValidator.validate("left", left, settings));
        errors.addAll(operandValidator.validate("right", right, settings));
        Operation selectedOperation = Operation.fromSymbol(operation).orElse(null);
        if (selectedOperation == null) {
            errors.add(new ValidationError("operation", "UNSUPPORTED_OPERATION",
                    "Provide exactly one supported operation: +, -, *, or /.", operation,
                    Map.of("allowedValues", Operation.supportedSymbols())));
        }
        if (!errors.isEmpty()) {
            throw new CalculatorException("VALIDATION_FAILED", "Correct the listed fields and retry.", errors);
        }
        BigDecimal leftValue = new BigDecimal(left);
        BigDecimal rightValue = new BigDecimal(right);
        if (selectedOperation == Operation.DIVIDE && rightValue.signum() == 0) {
            throw new CalculatorException("DIVISION_BY_ZERO", "Right operand must not be zero.",
                    List.of(new ValidationError("right", "DIVISION_BY_ZERO",
                            "Provide a non-zero right operand when dividing.", right, Map.of())));
        }
        BigDecimal result = performCalculation(leftValue, selectedOperation, rightValue, settings);
        return result.stripTrailingZeros().toPlainString();
    }

    private BigDecimal performCalculation(
            BigDecimal left, Operation operation, BigDecimal right, CalculatorSettings settings) {
        return switch (operation) {
            case ADD -> left.add(right);
            case SUBTRACT -> left.subtract(right);
            case MULTIPLY -> left.multiply(right);
            case DIVIDE -> left.divide(right, settings.divisionScale(), RoundingMode.HALF_UP);
        };
    }
}
