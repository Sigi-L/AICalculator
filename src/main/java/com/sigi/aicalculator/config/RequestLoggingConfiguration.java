package com.sigi.aicalculator.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sigi.aicalculator.logging.LogPayloadFormatter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RequestLoggingProperties.class)
public class RequestLoggingConfiguration {

    @Bean
    LogPayloadFormatter logPayloadFormatter(ObjectMapper objectMapper, RequestLoggingProperties properties) {
        return new LogPayloadFormatter(objectMapper, properties.maxPayloadLength());
    }
}
