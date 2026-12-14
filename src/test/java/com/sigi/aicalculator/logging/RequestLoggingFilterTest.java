package com.sigi.aicalculator.logging;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter(new LogPayloadFormatter(new ObjectMapper(), 256));
    private final Logger logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>() {
        @Override
        protected void append(ILoggingEvent event) {
            event.prepareForDeferredProcessing();
            super.append(event);
        }
    };
    private Map<String, String> previousContext;

    @BeforeEach
    void captureLogs() {
        previousContext = MDC.getCopyOfContextMap();
        MDC.clear();
        appender.list = new CopyOnWriteArrayList<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void restoreContext() {
        logger.detachAppender(appender);
        appender.stop();
        MDC.setContextMap(previousContext);
    }

    @Test
    void generatesTraceIdBeforeChainAndClearsContextAfterSuccess() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET", "/api/config"), response, (request, servletResponse) -> {
            assertThat(MDC.get(RequestLoggingFilter.TRACE_ID_KEY))
                    .isEqualTo(response.getHeader(RequestLoggingFilter.TRACE_ID_HEADER));
            assertThat(UUID.fromString(MDC.get(RequestLoggingFilter.TRACE_ID_KEY))).isNotNull();
        });
        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
        assertThat(appender.list).hasSize(2);
        assertThat(appender.list).allSatisfy(event -> assertThat(event.getMDCPropertyMap())
                .containsEntry("traceId", response.getHeader("X-Trace-Id")));
    }

    @Test
    void restoresPreviousContextEvenWhenChainThrows() {
        Map<String, String> outer = Map.of("traceId", "outer", "unrelated", "keep");
        MDC.setContextMap(outer);
        ServletException failure = new ServletException("simulated filter-chain failure");
        assertThat(assertThrows(ServletException.class, () -> filter.doFilter(
                new MockHttpServletRequest("POST", "/api/calculations"), new MockHttpServletResponse(),
                (request, response) -> { throw failure; }))).isSameAs(failure);
        assertThat(MDC.getCopyOfContextMap()).isEqualTo(outer);
        assertThat(appender.list.stream().filter(event -> event.getThrowableProxy() != null).count()).isEqualTo(1);
        assertThat(appender.list.getLast().getFormattedMessage()).contains("status=500");
    }

    @Test
    void consecutiveRequestsOnSameThreadReceiveDifferentIdsWithoutLeakingPayloads() throws Exception {
        MockHttpServletResponse first = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("POST", "/first"), first, (request, response) ->
                MDC.put(RequestLoggingFilter.INPUT_KEY, "first-only-input"));
        MockHttpServletResponse second = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET", "/second"), second, (request, response) -> {
            assertThat(MDC.get(RequestLoggingFilter.INPUT_KEY)).isEqualTo("[empty]");
            assertThat(MDC.get(RequestLoggingFilter.OUTCOME_KEY)).isNull();
        });
        assertThat(first.getHeader("X-Trace-Id")).isNotEqualTo(second.getHeader("X-Trace-Id"));
        assertThat(appender.list.getLast().getFormattedMessage()).doesNotContain("first-only-input");
        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
    }

    @Test
    void concurrentRequestsUseIndependentIdsAndCleanWorkerThreads() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<java.util.concurrent.Future<String>> requests = new java.util.ArrayList<>();
            for (int index = 0; index < 20; index++) {
                requests.add(executor.submit(() -> {
                    MockHttpServletResponse response = new MockHttpServletResponse();
                    filter.doFilter(new MockHttpServletRequest("GET", "/api/config"), response,
                            (request, result) -> assertThat(MDC.get("traceId")).isEqualTo(response.getHeader("X-Trace-Id")));
                    assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
                    return response.getHeader("X-Trace-Id");
                }));
            }
            List<String> ids = new java.util.ArrayList<>();
            for (var request : requests) {
                ids.add(request.get(5, TimeUnit.SECONDS));
            }
            assertThat(ids).hasSize(20).doesNotHaveDuplicates();
        }
    }
}
