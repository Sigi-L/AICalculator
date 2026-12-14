package com.sigi.aicalculator.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sigi.aicalculator.logging.LogPayloadFormatter;
import com.sigi.aicalculator.logging.SpringBootLogLevelController;
import com.sigi.aicalculator.service.ApplicationLogLevelController;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RequestLoggingProperties.class)
public class RequestLoggingConfiguration {

    @Bean
    ApplicationLogLevelController applicationLogLevelController() {
        return new SpringBootLogLevelController(LoggingSystem.get(RequestLoggingConfiguration.class.getClassLoader()));
    }

    @Bean
    LogPayloadFormatter logPayloadFormatter(ObjectMapper objectMapper, RequestLoggingProperties properties) {
        return new LogPayloadFormatter(objectMapper, properties.maxPayloadLength());
    }
}
