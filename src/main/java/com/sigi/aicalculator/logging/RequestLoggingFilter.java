package com.sigi.aicalculator.logging;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";
    public static final String TRACE_ID_KEY = "traceId";
    static final String INPUT_KEY = "requestInput";
    static final String OUTCOME_KEY = "requestOutcome";

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestLoggingFilter.class);
    private final LogPayloadFormatter formatter;

    public RequestLoggingFilter(LogPayloadFormatter formatter) {
        this.formatter = formatter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Map<String, String> previousContext = MDC.getCopyOfContextMap();
        String traceId = UUID.randomUUID().toString();
        MDC.put(TRACE_ID_KEY, traceId);
        boolean emptyBody = request.getContentLengthLong() <= 0 && request.getHeader("Transfer-Encoding") == null;
        MDC.put(INPUT_KEY, emptyBody ? "[empty]" : "[not parsed]");
        MDC.remove(OUTCOME_KEY);
        response.setHeader(TRACE_ID_HEADER, traceId);
        long startedAt = System.nanoTime();
        Throwable failure = null;
        try {
            LOGGER.info("request_received method={} path={}", formatter.text(request.getMethod()),
                    formatter.text(request.getRequestURI()));
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException exception) {
            failure = exception;
            throw exception;
        } finally {
            try {
                logCompletion(request, response, startedAt, failure);
            } finally {
                MDC.setContextMap(previousContext);
            }
        }
    }

    private void logCompletion(HttpServletRequest request, HttpServletResponse response,
                               long startedAt, Throwable failure) {
        int status = failure != null && response.getStatus() < 400 ? 500 : response.getStatus();
        long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
        String outcome = MDC.get(OUTCOME_KEY);
        if (outcome == null) {
            outcome = failure == null ? "[no response body]" : "[unhandled failure]";
        }
        if (failure != null) {
            LOGGER.error("Unhandled request failure", failure);
        }
        var event = status >= 500 ? LOGGER.atError() : status >= 400 ? LOGGER.atWarn() : LOGGER.atInfo();
        event.log("request_completed method={} path={} input={} outcome={} status={} durationMs={}",
                formatter.text(request.getMethod()), formatter.text(request.getRequestURI()),
                MDC.get(INPUT_KEY), outcome, status, durationMs);
    }
}
