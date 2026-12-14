package com.sigi.aicalculator.controller;

import java.util.Map;

import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.service.CalculatorConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "calculator.max-integer-digits=8",
        "calculator.max-fraction-digits=4",
        "calculator.division-scale=5",
        "calculator-input.max-operand-length=1200", "calculator.log-level=INFO"
})
@AutoConfigureMockMvc
@Import(ConfigControllerTest.FailureController.class)
class ConfigControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CalculatorConfigService configService;

    @BeforeEach
    void resetExplicitTestSettings() {
        configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 8, "MAX_FRACTION_DIGITS", 4, "DIVISION_SCALE", 5, "LOG_LEVEL", "INFO"));
    }

    @Test
    void getReturnsWritableSettingsAndReadOnlyRequirements() throws Exception {
        mockMvc.perform(get("/api/config"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(5)))
                .andExpect(jsonPath("$.MAX_INTEGER_DIGITS").value(8))
                .andExpect(jsonPath("$.MAX_FRACTION_DIGITS").value(4))
                .andExpect(jsonPath("$.DIVISION_SCALE").value(5))
                .andExpect(jsonPath("$.LOG_LEVEL").value("INFO"))
                .andExpect(jsonPath("$.requirements.requiredFields", org.hamcrest.Matchers.contains("left", "operation", "right")))
                .andExpect(jsonPath("$.requirements.fieldType").value("string"))
                .andExpect(jsonPath("$.requirements.validOperators", org.hamcrest.Matchers.contains("+", "-", "*", "/")))
                .andExpect(jsonPath("$.requirements.minimumOperand").value("-99999999.9999"))
                .andExpect(jsonPath("$.requirements.maximumOperand").value("99999999.9999"))
                .andExpect(jsonPath("$.requirements.maximumIntegerDigits").value(8))
                .andExpect(jsonPath("$.requirements.maximumFractionDigits").value(4))
                .andExpect(jsonPath("$.requirements.maximumOperandLength").value(1200))
                .andExpect(jsonPath("$.requirements.leadingZerosAllowed").value(true));
    }

    @Test
    void patchReturnsFullConfigAndSubsequentGetMatchesIt() throws Exception {
        String response = mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_FRACTION_DIGITS\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.*", hasSize(5)))
                .andExpect(jsonPath("$.MAX_INTEGER_DIGITS").value(8))
                .andExpect(jsonPath("$.MAX_FRACTION_DIGITS").value(2))
                .andExpect(jsonPath("$.DIVISION_SCALE").value(5))
                .andExpect(jsonPath("$.LOG_LEVEL").value("INFO"))
                .andExpect(jsonPath("$.requirements.maximumFractionDigits").value(2))
                .andExpect(jsonPath("$.requirements.maximumOperand").value("99999999.99"))
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(get("/api/config")).andExpect(status().isOk()).andExpect(content().json(response));
    }

    @Test
    void updatesMultipleFieldsAndAcceptsZeroWhereAllowed() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_INTEGER_DIGITS\":1,\"MAX_FRACTION_DIGITS\":0,\"DIVISION_SCALE\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.MAX_INTEGER_DIGITS").value(1))
                .andExpect(jsonPath("$.MAX_FRACTION_DIGITS").value(0))
                .andExpect(jsonPath("$.DIVISION_SCALE").value(0));
    }

    @Test
    void invalidPatchExplainsCorrectionAndLeavesAllSettingsUnchanged() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_INTEGER_DIGITS\":2,\"DIVISION_SCALE\":101}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("DIVISION_SCALE"))
                .andExpect(jsonPath("$.errors[0].code").value("CONFIG_OUT_OF_RANGE"))
                .andExpect(jsonPath("$.errors[0].message", containsString("between 0 and 100")))
                .andExpect(jsonPath("$.errors[0].rejectedValue").value("101"))
                .andExpect(jsonPath("$.errors[0].minimum").value(0))
                .andExpect(jsonPath("$.errors[0].maximum").value(100))
                .andExpect(jsonPath("$.errors[0].actual").value(101));
        assertInitialSettings();
    }

    @Test
    void reportsIndependentFieldErrorsTogether() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_INTEGER_DIGITS\":null,\"MAX_FRACTION_DIGITS\":-1,\"DIVISION_SCALE\":\"2\",\"unknown\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(4)))
                .andExpect(jsonPath("$.errors[*].code", hasItem("UNKNOWN_SETTING")))
                .andExpect(jsonPath("$.errors[*].code", hasItem("CONFIG_VALUE_REQUIRED")))
                .andExpect(jsonPath("$.errors[*].code", hasItem("CONFIG_OUT_OF_RANGE")))
                .andExpect(jsonPath("$.errors[*].code", hasItem("INVALID_CONFIG_TYPE")));
        assertInitialSettings();
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"2\"", "2.0", "2e0", "true", "[]", "{}"})
    void rejectsNullAndNonIntegerSettingValues(String value) throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"DIVISION_SCALE\":" + value + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("DIVISION_SCALE"));
        assertInitialSettings();
    }

    @Test
    void rejectsVeryLargeIntegersWithoutOverflow() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"DIVISION_SCALE\":999999999999999999999999999999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("CONFIG_OUT_OF_RANGE"));
        assertInitialSettings();
    }

    @Test
    void rejectsEmptyUpdates() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("EMPTY_CONFIG_UPDATE"));
        assertInitialSettings();
    }

    @Test
    void rejectsUnknownAndStartupOnlySettings() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_OPERAND_LENGTH\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("UNKNOWN_SETTING"))
                .andExpect(jsonPath("$.errors[0].allowedValues", hasSize(4)));
        assertInitialSettings();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[]", "1", "\"text\"", "{", "{\"DIVISION_SCALE\":2,}",
            "{\"DIVISION_SCALE\":2,\"DIVISION_SCALE\":3}", "{\"DIVISION_SCALE\":2} {}"})
    void rejectsMalformedNonObjectDuplicateAndTrailingJson(String body) throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_JSON"))
                .andExpect(jsonPath("$.errors[0].field").value("body"));
        assertInitialSettings();
    }

    @Test
    void malformedJsonIncludesUsefulLocationWithoutInternalReason() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON).content("{\"DIVISION_SCALE\":}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].line").value(1))
                .andExpect(jsonPath("$.errors[0].column").isNumber())
                .andExpect(jsonPath("$.errors[0].reason").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("com.fasterxml.jackson"))));
    }

    @Test
    void preservesMethodNotAllowedStatusAndAllowHeader() throws Exception {
        mockMvc.perform(post("/api/config").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("PATCH")))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.errors[0].allowedMethods", hasItem("PATCH")));
        assertInitialSettings();
    }

    @Test
    void preservesUnsupportedContentTypeStatus() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.TEXT_PLAIN).content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        assertInitialSettings();
    }

    @Test
    void preservesUnknownRouteStatus() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void unexpectedFailureDoesNotExposeExceptionDetails() throws Exception {
        mockMvc.perform(get("/test/failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(0)))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("private failure detail"))));
    }

    @Test
    void requirementsCannotBeUpdatedAndInvalidPatchPreservesAllFields() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_INTEGER_DIGITS\":2,\"requirements\":{\"fieldType\":\"number\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("requirements"))
                .andExpect(jsonPath("$.errors[0].code").value("UNKNOWN_SETTING"));
        assertInitialSettings();
    }

    @Test
    void patchUpdatesRequirementsAndHandlesZeroFractionDigits() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_INTEGER_DIGITS\":1,\"MAX_FRACTION_DIGITS\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requirements.maximumIntegerDigits").value(1))
                .andExpect(jsonPath("$.requirements.maximumFractionDigits").value(0))
                .andExpect(jsonPath("$.requirements.minimumOperand").value("-9"))
                .andExpect(jsonPath("$.requirements.maximumOperand").value("9"));
    }

    @Test
    void concurrentUpdatesCannotMixSettingsAndRequirementsInGetResponses() throws Exception {
        var finished = new java.util.concurrent.CountDownLatch(1);
        configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 1, "MAX_FRACTION_DIGITS", 0));
        try (var executor = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var writer = executor.submit(() -> {
                while (!finished.await(1, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 1));
                    configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2));
                }
                return null;
            });
            try {
                var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                for (int iteration = 0; iteration < 30; iteration++) {
                    var response = mockMvc.perform(get("/api/config")).andExpect(status().isOk()).andReturn().getResponse();
                    var body = mapper.readTree(response.getContentAsString());
                    int digits = body.get("MAX_INTEGER_DIGITS").asInt();
                    assertThat(body.at("/requirements/maximumIntegerDigits").asInt()).isEqualTo(digits);
                    assertThat(body.at("/requirements/maximumOperand").asText()).isEqualTo("9".repeat(digits));
                }
            } finally {
                finished.countDown();
            }
            writer.get(5, java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    @AfterEach
    void restoreApplicationLogging() {
        configService.updateConfiguration(Map.of("LOG_LEVEL", "INFO"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEBUG", "INFO", "WARN", "ERROR"})
    void patchUpdatesLogLevelAndPreservesNumericSettings(String level) throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"LOG_LEVEL\":\"" + level + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.LOG_LEVEL").value(level))
                .andExpect(jsonPath("$.MAX_INTEGER_DIGITS").value(8))
                .andExpect(jsonPath("$.MAX_FRACTION_DIGITS").value(4))
                .andExpect(jsonPath("$.DIVISION_SCALE").value(5))
                .andExpect(jsonPath("$.requirements.maximumIntegerDigits").value(8));
        mockMvc.perform(get("/api/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.LOG_LEVEL").value(level));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"VERBOSE\"", "\"debug\"", "1", "true", "[]", "{}"})
    void invalidLogLevelPreventsOtherwiseValidNumericUpdate(String value) throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_INTEGER_DIGITS\":2,\"LOG_LEVEL\":" + value + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("LOG_LEVEL"));
        assertInitialSettings();
        mockMvc.perform(get("/api/config")).andExpect(jsonPath("$.LOG_LEVEL").value("INFO"));
    }

    @Test
    void invalidNumericSettingPreventsOtherwiseValidLogLevelChange() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"MAX_INTEGER_DIGITS\":0,\"LOG_LEVEL\":\"DEBUG\"}"))
                .andExpect(status().isBadRequest());
        assertInitialSettings();
        mockMvc.perform(get("/api/config")).andExpect(jsonPath("$.LOG_LEVEL").value("INFO"));
    }

    private void assertInitialSettings() {
        assertThat(configService.getConfiguration().calculatorSettings()).isEqualTo(new CalculatorSettings(8, 4, 5));
    }

    @RestController
    public static class FailureController {
        @GetMapping("/test/failure")
        public String fail() {
            throw new IllegalStateException("private failure detail");
        }
    }
}
