package com.vinsguru.netflux.config;

public record ServiceDatabaseConfig(String component,
                                    String databaseName,
                                    String username,
                                    String secretConstructId,
                                    String secretNamePrefix,
                                    ParameterConfig secretArnParameter) {
}
