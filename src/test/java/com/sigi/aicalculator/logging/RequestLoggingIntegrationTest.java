package com.sigi.aicalculator.logging;

import java.util.Map;
import java.util.UUID;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sigi.aicalculator.service.CalculatorConfigService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "calculator.max-integer-digits=8", "calculator.max-fraction-digits=4", "calculator.division-scale=5",
        "calculator-input.max-operand-length=1200", "calculator.log-level=INFO", "request-logging.max-payload-length=1024"
})
@AutoConfigureMockMvc
@Import(RequestLoggingIntegrationTest.LoggingFailureController.class)
class RequestLoggingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private CalculatorConfigService configService;

    private final Logger logger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>() {
        @Override
        protected void append(ILoggingEvent event) {
            event.prepareForDeferredProcessing();
            super.append(event);
        }
    };

    @BeforeEach
    void captureLogs() {
        configService.updateConfiguration(Map.of("MAX_INTEGER_DIGITS", 8, "MAX_FRACTION_DIGITS", 4, "DIVISION_SCALE", 5, "LOG_LEVEL", "INFO"));
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void stopCapture() {
        logger.detachAppender(appender);
        appender.stop();
        configService.updateConfiguration(Map.of("LOG_LEVEL", "INFO"));
        assertThat(MDC.get("traceId")).isNull();
        assertThat(MDC.get(RequestLoggingFilter.INPUT_KEY)).isNull();
        assertThat(MDC.get(RequestLoggingFilter.OUTCOME_KEY)).isNull();
    }

    @Test
    void correlatesSuccessWithParsedInputResultStatusAndDurationWithoutCredentials() throws Exception {
        var response = mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Trace-Id", "caller-supplied-id")
                        .header("Authorization", "Bearer auth-secret")
                        .header("Cookie", "session=cookie-secret")
                        .queryParam("token", "query-secret")
                        .content("{\"left\":\"12.50\",\"operation\":\"+\",\"right\":\"-2\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result").value("10.5"))
                .andReturn().getResponse();
        String traceId = response.getHeader("X-Trace-Id");
        assertThat(UUID.fromString(traceId)).isNotNull();
        assertThat(traceId).isNotEqualTo("caller-supplied-id");
        assertCorrelated(traceId);
        String logs = messages();
        assertThat(logs).contains("request_received", "request_completed", "12.50", "-2", "10.5", "status=200", "durationMs=")
                .doesNotContain("auth-secret", "cookie-secret", "query-secret", "caller-supplied-id");
        assertThat(completion().getFormattedMessage()).containsPattern("durationMs=\\d+");
    }

    @Test
    void getConfigLogsEmptyInputAndFullConfig() throws Exception {
        var response = mockMvc.perform(get("/api/config")).andExpect(status().isOk()).andReturn().getResponse();
        assertCorrelated(response.getHeader("X-Trace-Id"));
        assertThat(completion().getFormattedMessage()).contains("input=[empty]", "MAX_INTEGER_DIGITS", "MAX_FRACTION_DIGITS", "DIVISION_SCALE");
    }

    @Test
    void patchLogsSuppliedFieldsAndFullResult() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON).content("{\"DIVISION_SCALE\":2}"))
                .andExpect(status().isOk());
        assertThat(completion().getMDCPropertyMap().get(RequestLoggingFilter.INPUT_KEY)).isEqualTo("{\"DIVISION_SCALE\":2}");
        assertThat(completion().getFormattedMessage()).contains("MAX_INTEGER_DIGITS", "MAX_FRACTION_DIGITS", "DIVISION_SCALE");
    }

    @Test
    void validationErrorHasMatchingTraceIdAndActionableDetailsInLogs() throws Exception {
        var response = mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"left\":\"1\",\"operation\":\"/\",\"right\":\"0\"}"))
                .andExpect(status().isBadRequest()).andReturn().getResponse();
        String traceId = response.getHeader("X-Trace-Id");
        assertThat(mapper.readTree(response.getContentAsString()).get("traceId").asText()).isEqualTo(traceId);
        assertCorrelated(traceId);
        assertThat(completion().getLevel()).isEqualTo(Level.WARN);
        assertThat(completion().getFormattedMessage()).contains("DIVISION_BY_ZERO", "non-zero", "status=400");
    }

    @Test
    void malformedJsonLogsSummaryAndLocationWithoutRawBodySnippet() throws Exception {
        var response = mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"left\":do_not_log_this_snippet}"))
                .andExpect(status().isBadRequest()).andReturn().getResponse();
        String traceId = response.getHeader("X-Trace-Id");
        assertThat(mapper.readTree(response.getContentAsString()).get("traceId").asText()).isEqualTo(traceId);
        assertCorrelated(traceId);
        assertThat(messages()).contains("MALFORMED_JSON", "line", "column").doesNotContain("do_not_log_this_snippet");
    }

    @Test
    void configUnknownAndNestedCredentialValuesAreRedactedFromLogs() throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"token-secret\",\"MAX_INTEGER_DIGITS\":{\"password\":\"nested-secret\"}}"))
                .andExpect(status().isBadRequest());
        assertThat(messages()).contains("[redacted]", "INVALID_CONFIG_TYPE")
                .doesNotContain("token-secret", "nested-secret");
    }

    @Test
    void oversizedInputPreviewIsBoundedAndMarkedWithoutChangingResponseDetails() throws Exception {
        var body = mapper.createObjectNode().put("left", "0".repeat(1201)).put("operation", "+").put("right", "1");
        mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].actual").value(1201));
        String preview = completion().getMDCPropertyMap().get(RequestLoggingFilter.INPUT_KEY);
        assertThat(preview).hasSizeLessThanOrEqualTo(1024).endsWith(" [truncated]");
    }

    @Test
    void inputLineBreakCannotCreateAnAdditionalLogLine() throws Exception {
        var body = mapper.createObjectNode().put("left", "1\nFORGED_EVENT").put("operation", "+").put("right", "1");
        mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest());
        assertThat(messages()).contains("\\nFORGED_EVENT").doesNotContain("\nFORGED_EVENT");
    }

    @ParameterizedTest
    @CsvSource({"/missing-route, 404", "/api/calculations, 405"})
    void standardHttpErrorsIncludeMatchingTraceIds(String path, int status) throws Exception {
        var response = mockMvc.perform(get(path)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(status);
        String traceId = response.getHeader("X-Trace-Id");
        assertThat(mapper.readTree(response.getContentAsString()).get("traceId").asText()).isEqualTo(traceId);
        assertCorrelated(traceId);
    }

    @Test
    void unsupportedContentTypeIncludesMatchingTraceId() throws Exception {
        var response = mockMvc.perform(post("/api/calculations").contentType(MediaType.TEXT_PLAIN).content("1+2"))
                .andExpect(status().isUnsupportedMediaType()).andReturn().getResponse();
        assertThat(mapper.readTree(response.getContentAsString()).get("traceId").asText())
                .isEqualTo(response.getHeader("X-Trace-Id"));
        assertCorrelated(response.getHeader("X-Trace-Id"));
    }

    @Test
    void unexpectedFailureLogsOneStackTraceWithMatchingResponseTraceId() throws Exception {
        var response = mockMvc.perform(get("/test/logging-failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message", containsString("Retry"))).andReturn().getResponse();
        String traceId = response.getHeader("X-Trace-Id");
        assertThat(mapper.readTree(response.getContentAsString()).get("traceId").asText()).isEqualTo(traceId);
        assertCorrelated(traceId);
        assertThat(appender.list.stream().filter(event -> event.getThrowableProxy() != null).count()).isEqualTo(1);
        assertThat(completion().getLevel()).isEqualTo(Level.ERROR);
        assertThat(response.getContentAsString()).doesNotContain("simulated logging failure");
    }

    @Test
    void unknownFieldReturnsFriendlyCorrectionAndLogsTechnicalTargetWithSameTraceId() throws Exception {
        configService.updateConfiguration(Map.of("LOG_LEVEL", "DEBUG"));
        var response = mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"left1\":\"do-not-log-unknown-value\",\"operation\":\"-\",\"right\":\"2\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message", containsString("'left1' is not supported")))
                .andExpect(jsonPath("$.errors[0].reason").doesNotExist())
                .andReturn().getResponse();
        String traceId = response.getHeader("X-Trace-Id");
        assertThat(response.getContentAsString()).doesNotContain("CalculationRequest", "UnrecognizedPropertyException");
        assertThat(messages()).contains("request_diagnostic", "UnrecognizedPropertyException", "CalculationRequest", "left1")
                .doesNotContain("do-not-log-unknown-value");
        assertCorrelated(traceId);
        assertThat(appender.list.stream().filter(event -> event.getThrowableProxy() != null).count()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"DEBUG, true, true", "INFO, true, true", "WARN, false, true", "ERROR, false, false"})
    void runtimeLevelImmediatelyFiltersSummariesAndFailures(String level, boolean infoEnabled, boolean warnEnabled)
            throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"LOG_LEVEL\":\"" + level + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.LOG_LEVEL").value(level));
        appender.list.clear();
        mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"left\":\"1\",\"operation\":\"+\",\"right\":\"2\"}"))
                .andExpect(status().isOk());
        assertThat(appender.list.stream().anyMatch(event -> event.getLevel() == Level.INFO
                && event.getFormattedMessage().startsWith("request_completed"))).isEqualTo(infoEnabled);
        appender.list.clear();
        mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"left\":\"1\",\"operation\":\"/\",\"right\":\"0\"}"))
                .andExpect(status().isBadRequest());
        assertThat(appender.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
                && event.getFormattedMessage().startsWith("request_completed"))).isEqualTo(warnEnabled);
        appender.list.clear();
        mockMvc.perform(get("/test/logging-failure")).andExpect(status().isInternalServerError());
        assertThat(appender.list.stream().filter(event -> event.getThrowableProxy() != null).count()).isEqualTo(1);
        assertThat(appender.list.stream().anyMatch(event -> event.getLevel() == Level.ERROR
                && event.getFormattedMessage().startsWith("request_completed"))).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"DEBUG, true", "INFO, false", "WARN, false", "ERROR, false"})
    void technicalRequestDiagnosticsAreVisibleOnlyAtDebug(String level, boolean diagnosticExpected) throws Exception {
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"LOG_LEVEL\":\"" + level + "\"}"))
                .andExpect(status().isOk());
        appender.list.clear();
        var response = mockMvc.perform(post("/api/calculations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"left1\":\"1\",\"operation\":\"+\",\"right\":\"2\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].reason").doesNotExist()).andReturn().getResponse();
        assertThat(mapper.readTree(response.getContentAsString()).get("traceId").asText())
                .isEqualTo(response.getHeader("X-Trace-Id"));
        var diagnostics = appender.list.stream().filter(event -> event.getFormattedMessage().startsWith("request_diagnostic")).toList();
        assertThat(!diagnostics.isEmpty()).isEqualTo(diagnosticExpected);
        assertThat(diagnostics).allSatisfy(event -> assertThat(event.getLevel()).isEqualTo(Level.DEBUG));
    }

    @Test
    void changingApplicationLevelDoesNotChangeFrameworkOrRootLoggers() throws Exception {
        Logger framework = (Logger) LoggerFactory.getLogger("org.springframework.web");
        Level rootBefore = logger.getEffectiveLevel();
        Level frameworkBefore = framework.getEffectiveLevel();
        mockMvc.perform(patch("/api/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"LOG_LEVEL\":\"ERROR\"}"))
                .andExpect(status().isOk());
        assertThat(logger.getEffectiveLevel()).isEqualTo(rootBefore);
        assertThat(framework.getEffectiveLevel()).isEqualTo(frameworkBefore);
    }

    private void assertCorrelated(String traceId) {
        assertThat(UUID.fromString(traceId)).isNotNull();
        assertThat(appender.list.stream().filter(event -> event.getLoggerName().startsWith("com.sigi.aicalculator")).toList())
                .isNotEmpty().allSatisfy(event -> assertThat(event.getMDCPropertyMap()).containsEntry("traceId", traceId));
    }

    private ILoggingEvent completion() {
        return appender.list.stream().filter(event -> event.getFormattedMessage().startsWith("request_completed"))
                .reduce((first, second) -> second).orElseThrow();
    }

    private String messages() {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).collect(java.util.stream.Collectors.joining(" | "));
    }

    @RestController
    public static class LoggingFailureController {
        @GetMapping("/test/logging-failure")
        public String fail() {
            throw new IllegalStateException("simulated logging failure");
        }
    }
}
