package com.sigi.aicalculator.config;

import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.service.CalculatorService;
import com.sigi.aicalculator.service.CalculationRequirementsService;
import com.sigi.aicalculator.service.CalculatorConfigService;
import com.sigi.aicalculator.validation.OperandValidator;
import com.sigi.aicalculator.validation.SettingsValidator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({CalculatorProperties.class, OperandValidationProperties.class})
public class CalculatorConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(CalculatorConfiguration.class);

    @Bean
    CalculatorSettings startupCalculatorSettings(CalculatorProperties properties) {
        return new CalculatorSettings(
                properties.maxIntegerDigits(), properties.maxFractionDigits(), properties.divisionScale());
    }

    @Bean
    SettingsValidator settingsValidator() {
        return new SettingsValidator();
    }

    @Bean
    CalculatorConfigService calculatorConfigService(CalculatorSettings startupSettings, SettingsValidator validator) {
        return new CalculatorConfigService(startupSettings, validator);
    }

    @Bean
    CalculationRequirementsService calculationRequirementsService(OperandValidationProperties properties) {
        return new CalculationRequirementsService(properties.maxOperandLength());
    }

    @Bean
    OperandValidator operandValidator(OperandValidationProperties properties) {
        return new OperandValidator(properties.maxOperandLength());
    }

    @Bean
    CalculatorService calculatorService(OperandValidator operandValidator) {
        return new CalculatorService(operandValidator);
    }

    @Bean
    ApplicationRunner logStartupSettings(CalculatorProperties properties, OperandValidationProperties inputProperties) {
        return args -> LOGGER.info(
                "Calculator startup settings: MAX_INTEGER_DIGITS={}, MAX_FRACTION_DIGITS={}, DIVISION_SCALE={}, MAX_OPERAND_LENGTH={}",
                properties.maxIntegerDigits(), properties.maxFractionDigits(), properties.divisionScale(),
                inputProperties.maxOperandLength());
    }
}
