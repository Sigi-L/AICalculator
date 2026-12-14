package com.sigi.aicalculator.logging;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sigi.aicalculator.controller.dto.ApiErrorDetail;
import com.sigi.aicalculator.controller.dto.ApiErrorResponse;
import com.sigi.aicalculator.controller.dto.CalculationRequest;
import com.sigi.aicalculator.controller.dto.CalculationResponse;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LogPayloadFormatterTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final LogPayloadFormatter formatter = new LogPayloadFormatter(mapper, 512);

    @Test
    void includesParsedCalculatorInputsAndResult() throws Exception {
        var input = mapper.readTree(formatter.input(new CalculationRequest("12.50", "+", "-2")));
        assertThat(input.get("left").asText()).isEqualTo("12.50");
        assertThat(input.get("operation").asText()).isEqualTo("+");
        assertThat(input.get("right").asText()).isEqualTo("-2");
        assertThat(formatter.output(new CalculationResponse("10.5"))).isEqualTo("{\"result\":\"10.5\"}");
    }

    @Test
    void redactsUnknownConfigValuesAndInvalidNestedValues() {
        String input = formatter.input(Map.of("token", "token-secret", "MAX_INTEGER_DIGITS",
                Map.of("password", "password-secret"), "DIVISION_SCALE", 2));
        assertThat(input).contains("[redacted]", "[invalid non-integer value]", "DIVISION_SCALE")
                .doesNotContain("token-secret", "password-secret");
    }

    @Test
    void logsDiagnosticLocationWithoutRawParserSnippetsOrInvalidConfigValues() {
        ApiErrorDetail detail = new ApiErrorDetail("DIVISION_SCALE", "INVALID_CONFIG_TYPE", "Use an integer.",
                "password-secret", Map.of("reason", "raw-secret", "line", 1, "column", 2));
        String output = formatter.output(new ApiErrorResponse("trace", "INVALID_REQUEST", "Fix the input.", List.of(detail)));
        assertThat(output).contains("trace", "INVALID_REQUEST", "line", "column")
                .doesNotContain("password-secret", "raw-secret", "reason");
    }

    @Test
    void encodesControlCharactersAndUnicodeLineSeparators() {
        String input = "1\nFORGED\r\t" + (char) 0x85 + (char) 0x2028 + (char) 0x2029;
        String encoded = formatter.text(input);
        assertThat(encoded).contains("\\n", "\\r", "\\t", "\\u0085", "\\u2028", "\\u2029");
        assertThat(encoded.chars().anyMatch(c -> c == '\n' || c == '\r' || c == '\t'
                || c == 0x85 || c == 0x2028 || c == 0x2029)).isFalse();
    }

    @Test
    void truncatesInputAndOutputWithinConfiguredLengthWithAMarker() {
        LogPayloadFormatter small = new LogPayloadFormatter(mapper, 64);
        assertThat(small.input(new CalculationRequest("1".repeat(2000), "+", "2")))
                .hasSizeLessThanOrEqualTo(64).endsWith(" [truncated]");
        assertThat(small.output(new CalculationResponse("9".repeat(2000))))
                .hasSizeLessThanOrEqualTo(64).endsWith(" [truncated]");
    }

    @Test
    void doesNotSplitSurrogatePairAtTruncationBoundary() {
        String output = new LogPayloadFormatter(mapper, 64).text("😀".repeat(100));
        assertThat(output).endsWith(" [truncated]");
        int marker = output.indexOf(" [truncated]");
        assertThat(Character.isHighSurrogate(output.charAt(marker - 1))).isFalse();
    }

    @Test
    void serializationFailureReturnsExplicitFallback() {
        ObjectMapper failingMapper = new ObjectMapper() {
            @Override
            public String writeValueAsString(Object value) throws JsonProcessingException {
                throw new JsonProcessingException("simulated log serializer failure") { };
            }
        };
        assertThat(new LogPayloadFormatter(failingMapper, 64).text("safe"))
                .isEqualTo("[log preview unavailable]");
    }

    @Test
    void rejectsInvalidPreviewLength() {
        assertThrows(IllegalArgumentException.class, () -> new LogPayloadFormatter(mapper, 63));
    }
}
