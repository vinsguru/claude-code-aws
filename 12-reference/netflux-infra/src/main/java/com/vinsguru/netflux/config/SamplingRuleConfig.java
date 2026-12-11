package com.vinsguru.netflux.config;

public record SamplingRuleConfig(String constructId,
                                 String ruleName,
                                 int priority,
                                 String urlPath,
                                 double fixedRate,
                                 int reservoirSize) {
}
