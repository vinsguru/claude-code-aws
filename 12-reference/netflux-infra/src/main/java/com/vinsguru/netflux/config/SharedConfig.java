package com.vinsguru.netflux.config;

public record SharedConfig(String environment,
                           String account,
                           String region,
                           RegistryConfig registry,
                           SharedObservabilityConfig observability) {
}
