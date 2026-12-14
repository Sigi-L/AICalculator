package com.sigi.aicalculator.service;

import com.sigi.aicalculator.model.ApplicationLogLevel;

@FunctionalInterface
public interface ApplicationLogLevelController {
    void apply(ApplicationLogLevel level);
}
