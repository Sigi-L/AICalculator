package com.sigi.aicalculator.controller;

import com.sigi.aicalculator.controller.dto.CalculationRequest;
import com.sigi.aicalculator.controller.dto.CalculationResponse;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.service.CalculatorConfigService;
import com.sigi.aicalculator.service.CalculatorService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/calculations", produces = MediaType.APPLICATION_JSON_VALUE)
public class CalculationController {

    private final CalculatorService calculatorService;
    private final CalculatorConfigService configService;

    public CalculationController(CalculatorService calculatorService, CalculatorConfigService configService) {
        this.calculatorService = calculatorService;
        this.configService = configService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public CalculationResponse calculate(@RequestBody CalculationRequest request) {
        CalculatorSettings settings = configService.getConfiguration().calculatorSettings();
        String result = calculatorService.calculate(request.left(), request.operation(), request.right(), settings);
        return new CalculationResponse(result);
    }
}
