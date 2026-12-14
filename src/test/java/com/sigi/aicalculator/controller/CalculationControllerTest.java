package com.sigi.aicalculator.controller;

import java.util.Map;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sigi.aicalculator.controller.dto.CalculationRequest;
import com.sigi.aicalculator.service.CalculatorConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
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
class CalculationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CalculatorConfigService configService;

    @BeforeEach
    void resetExplicitTestSettings() {
        configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 8, "MAX_FRACTION_DIGITS", 4, "DIVISION_SCALE", 5, "LOG_LEVEL", "INFO"));
    }

    @ParameterizedTest
    @CsvSource({
            "12.50, +, -2, 10.5",
            "0.1, +, 0.2, 0.3",
            "2, -, 5, -3",
            "-2.5, *, -4, 10",
            "1.2345, *, 1.2345, 1.52399025",
            "5, /, 2, 2.5",
            "1, /, 3, 0.33333",
            "2, /, 3, 0.66667",
            "-0, *, 2, 0",
            "99999999, +, 1, 100000000",
            "99999999, *, 99999999, 9999999800000001"
    })
    void calculatesUsingStringOperandsAndReturnsOnePlainStringResult(
            String left, String operation, String right, String expected) throws Exception {
        calculate(left, operation, right)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(1)))
                .andExpect(jsonPath("$.result").isString())
                .andExpect(jsonPath("$.result").value(expected));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0", "0.0000", "-000.00"})
    void divisionByZeroIdentifiesTheFieldAndCorrection(String right) throws Exception {
        calculate("1", "/", right)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DIVISION_BY_ZERO"))
                .andExpect(jsonPath("$.errors[0].field").value("right"))
                .andExpect(jsonPath("$.errors[0].rejectedValue").value(right))
                .andExpect(jsonPath("$.errors[0].message", containsString("non-zero")));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"ADD", "%", "x", " +", "++"})
    void unsupportedOperationsListTheAllowedSymbols(String operation) throws Exception {
        calculate("1", operation, "2")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("operation"))
                .andExpect(jsonPath("$.errors[0].code").value("UNSUPPORTED_OPERATION"))
                .andExpect(jsonPath("$.errors[0].allowedValues", hasItems("+", "-", "*", "/")));
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rejectsMissingOrEmptyOperands(String left) throws Exception {
        calculate(left, "+", "1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("left"))
                .andExpect(jsonPath("$.errors[0].code").value("OPERAND_REQUIRED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1e3", "1E3", "1,5", "+1", ".5", "5.", " 1", "1 ", "NaN", "1\n"})
    void rejectsInvalidDecimalStringsWithAFormatCorrection(String operand) throws Exception {
        calculate("1", "+", operand)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("right"))
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_NUMBER_FORMAT"))
                .andExpect(jsonPath("$.errors[0].rejectedValue").value(operand))
                .andExpect(jsonPath("$.errors[0].message", containsString("12.50")));
    }

    @Test
    void collectsAllMissingFieldsWhenRequestCanBeBound() throws Exception {
        postJson("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(3)))
                .andExpect(jsonPath("$.errors[*].field", hasItems("left", "right", "operation")));
    }

    @Test
    void collectsIndependentDigitLimitAndOperationErrors() throws Exception {
        calculate("123456789.12345", "%", "1e3")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(4)))
                .andExpect(jsonPath("$.errors[0].field").value("left"))
                .andExpect(jsonPath("$.errors[0].code").value("MAX_INTEGER_DIGITS_EXCEEDED"))
                .andExpect(jsonPath("$.errors[0].actual").value(9))
                .andExpect(jsonPath("$.errors[0].maximum").value(8))
                .andExpect(jsonPath("$.errors[1].code").value("MAX_FRACTION_DIGITS_EXCEEDED"))
                .andExpect(jsonPath("$.errors[1].actual").value(5))
                .andExpect(jsonPath("$.errors[1].maximum").value(4))
                .andExpect(jsonPath("$.errors[2].field").value("right"))
                .andExpect(jsonPath("$.errors[3].field").value("operation"));
    }

    @ParameterizedTest
    @MethodSource("nonStringFields")
    void rejectsJsonTypeCoercionForEveryRequestField(String field, String rawJson) throws Exception {
        ObjectNode body = objectMapper.createObjectNode().put("left", "1").put("operation", "+").put("right", "2");
        body.set(field, objectMapper.readTree(rawJson));
        postJson(body.toString())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_FIELD_TYPE"))
                .andExpect(jsonPath("$.errors[0].expectedType").value("string"))
                .andExpect(jsonPath("$.errors[0].reason").doesNotExist())
                .andExpect(jsonPath("$.errors[0].message", containsString("JSON string")));
    }

    static Stream<Arguments> nonStringFields() {
        return Stream.of("left", "right", "operation")
                .flatMap(field -> Stream.of("1", "1.5", "1e3", "true", "[]", "{}")
                        .map(value -> Arguments.of(field, value)));
    }

    @Test
    void rejectsUnknownFieldsAndListsTheCorrectNames() throws Exception {
        postJson("{\"left\":\"1\",\"operation\":\"+\",\"right\":\"2\",\"leftOperand\":\"3\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value("leftOperand"))
                .andExpect(jsonPath("$.message").value("The request contains an unsupported field."))
                .andExpect(jsonPath("$.errors[0].message", containsString("'leftOperand' is not supported")))
                .andExpect(jsonPath("$.errors[0].reason").doesNotExist())
                .andExpect(jsonPath("$.errors[0].line").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("com.sigi.aicalculator"))))
                .andExpect(jsonPath("$.errors[0].code").value("UNKNOWN_FIELD"))
                .andExpect(jsonPath("$.errors[0].allowedFields", hasItems("left", "operation", "right")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[]", "1", "\"text\"", "{",
            "{\"left\":\"1\",\"operation\":\"+\",\"right\":\"2\",}",
            "{\"left\":\"1\",\"operation\":\"+\",\"right\":\"2\",\"left\":\"3\"}",
            "{\"left\":\"1\",\"operation\":\"+\",\"right\":\"2\"} {}"})
    void rejectsMalformedNonObjectDuplicateAndTrailingJson(String body) throws Exception {
        postJson(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_JSON"))
                .andExpect(jsonPath("$.errors[0].field").value("body"));
    }

    @Test
    void acceptsRawLengthBoundaryAndRejectsOneCharacterOverIt() throws Exception {
        calculate("0".repeat(1199) + "1", "+", "0")
                .andExpect(status().isOk()).andExpect(jsonPath("$.result").value("1"));
        calculate("0".repeat(1200) + "1", "+", "0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("OPERAND_TOO_LONG"))
                .andExpect(jsonPath("$.errors[0].actual").value(1201))
                .andExpect(jsonPath("$.errors[0].maximum").value(1200))
                .andExpect(jsonPath("$.errors[0].rejectedValue").doesNotExist());
    }

    @Test
    void successfulConfigPatchChangesFollowingCalculationPrecision() throws Exception {
        calculate("1", "/", "3").andExpect(status().isOk()).andExpect(jsonPath("$.result").value("0.33333"));
        patchConfig("{\"DIVISION_SCALE\":2}").andExpect(status().isOk());
        calculate("1", "/", "3").andExpect(status().isOk()).andExpect(jsonPath("$.result").value("0.33"));
        patchConfig("{\"DIVISION_SCALE\":101}").andExpect(status().isBadRequest());
        calculate("1", "/", "3").andExpect(status().isOk()).andExpect(jsonPath("$.result").value("0.33"));
    }

    @Test
    void successfulConfigPatchChangesFollowingInputValidationLimits() throws Exception {
        calculate("12.34", "+", "0").andExpect(status().isOk());
        patchConfig("{\"MAX_INTEGER_DIGITS\":1,\"MAX_FRACTION_DIGITS\":1}").andExpect(status().isOk());
        calculate("12.34", "+", "0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)))
                .andExpect(jsonPath("$.errors[0].maximum").value(1))
                .andExpect(jsonPath("$.errors[1].maximum").value(1));
    }

    @Test
    void readsOneConsistentConfigurationDuringConcurrentUpdates() throws Exception {
        configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2, "DIVISION_SCALE", 2));
        try (var executor = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var writer = executor.submit(() -> {
                for (int iteration = 0; iteration < 100; iteration++) {
                    configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 1, "DIVISION_SCALE", 1));
                    configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 2, "DIVISION_SCALE", 2));
                }
            });
            for (int iteration = 0; iteration < 40; iteration++) {
                var response = calculate("12", "/", "7").andReturn().getResponse();
                var body = objectMapper.readTree(response.getContentAsString());
                if (response.getStatus() == 200) {
                    org.assertj.core.api.Assertions.assertThat(body.get("result").asText()).isEqualTo("1.71");
                } else {
                    org.assertj.core.api.Assertions.assertThat(response.getStatus()).isEqualTo(400);
                    org.assertj.core.api.Assertions.assertThat(body.at("/errors/0/code").asText())
                            .isEqualTo("MAX_INTEGER_DIGITS_EXCEEDED");
                    org.assertj.core.api.Assertions.assertThat(body.at("/errors/0/maximum").asInt()).isEqualTo(1);
                }
            }
            writer.get(5, java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    @Test
    void preservesWrongMethodStatusAndAllowedMethod() throws Exception {
        mockMvc.perform(get("/api/calculations"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("POST")))
                .andExpect(jsonPath("$.errors[0].allowedMethods", hasItem("POST")));
    }

    @Test
    void preservesUnsupportedContentTypeStatus() throws Exception {
        mockMvc.perform(post("/api/calculations").contentType(MediaType.TEXT_PLAIN).content("1+2"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    private ResultActions calculate(String left, String operation, String right) throws Exception {
        return postJson(objectMapper.writeValueAsString(new CalculationRequest(left, operation, right)));
    }

    private ResultActions postJson(String body) throws Exception {
        return mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions patchConfig(String body) throws Exception {
        return mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
