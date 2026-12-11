package com.vinsguru.netflux.config;

public record EnvironmentSecretConfig(String variable,
                                      String secretImport,
                                      String field,
                                      String parameterImport) {
}
