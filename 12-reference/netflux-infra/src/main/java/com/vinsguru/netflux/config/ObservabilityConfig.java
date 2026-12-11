package com.vinsguru.netflux.config;

public record ObservabilityConfig(String stackId,
                                  String overviewDashboardConstructId,
                                  String overviewDashboardName,
                                  String applicationSignalsNamespace,
                                  String ecsNamespace,
                                  int periodSeconds,
                                  InstrumentationConfig instrumentation) {
}
