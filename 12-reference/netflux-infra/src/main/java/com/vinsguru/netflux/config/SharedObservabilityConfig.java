package com.vinsguru.netflux.config;

import java.util.List;

public record SharedObservabilityConfig(String stackId,
                                        String discoveryConstructId,
                                        String samplingRuleWildcard,
                                        int samplingRuleVersion,
                                        List<SamplingRuleConfig> samplingRules) {
}
