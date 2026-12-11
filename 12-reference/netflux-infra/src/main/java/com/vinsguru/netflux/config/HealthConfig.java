package com.vinsguru.netflux.config;

public record HealthConfig(String path,
                           int intervalSeconds,
                           int timeoutSeconds,
                           int retries,
                           int startPeriodSeconds) {
}
