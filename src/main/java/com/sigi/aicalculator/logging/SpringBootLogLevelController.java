package com.sigi.aicalculator.logging;

import java.util.Objects;

import com.sigi.aicalculator.model.ApplicationLogLevel;
import com.sigi.aicalculator.service.ApplicationLogLevelController;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;

public final class SpringBootLogLevelController implements ApplicationLogLevelController {

    private final LoggingSystem loggingSystem;

    public SpringBootLogLevelController(LoggingSystem loggingSystem) {
        this.loggingSystem = Objects.requireNonNull(loggingSystem);
    }

    @Override
    public void apply(ApplicationLogLevel level) {
        loggingSystem.setLogLevel("com.sigi.aicalculator", LogLevel.valueOf(level.name()));
    }
}
