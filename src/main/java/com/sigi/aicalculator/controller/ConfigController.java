package com.sigi.aicalculator.controller;

import java.util.Map;

import com.sigi.aicalculator.controller.dto.ConfigResponse;
import com.sigi.aicalculator.service.CalculatorConfigService;
import com.sigi.aicalculator.service.CalculationRequirementsService;
import com.sigi.aicalculator.model.RuntimeConfiguration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/config", produces = MediaType.APPLICATION_JSON_VALUE)
public class ConfigController {

    private final CalculatorConfigService configService;

    private final CalculationRequirementsService requirementsService;

    public ConfigController(CalculatorConfigService configService, CalculationRequirementsService requirementsService) {
        this.configService = configService;
        this.requirementsService = requirementsService;
    }

    @GetMapping
    public ConfigResponse getConfig() {
        RuntimeConfiguration configuration = configService.getConfiguration();
        return ConfigResponse.from(configuration, requirementsService.describe(configuration.calculatorSettings()));
    }

    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ConfigResponse updateConfig(@RequestBody Map<String, Object> updates) {
        RuntimeConfiguration configuration = configService.updateConfiguration(updates);
        return ConfigResponse.from(configuration, requirementsService.describe(configuration.calculatorSettings()));
    }
}
