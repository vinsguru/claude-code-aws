package com.vinsguru.netflux;

import com.vinsguru.netflux.config.SharedConfig;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedObservabilityStackTest {

    private final SharedConfig config = TestApps.sharedConfig();

    @Test
    void createsOneApplicationSignalsDiscovery() {
        var template = TestApps.template(TestApps.sharedApp(), config.observability().stackId());

        template.resourceCountIs("AWS::ApplicationSignals::Discovery", 1);
    }

    @Test
    void dropsHealthCheckTracesAndSamplesEveryRequest() {
        var observability = config.observability();
        var template = TestApps.template(TestApps.sharedApp(), observability.stackId());
        var wildcard = observability.samplingRuleWildcard();

        template.resourceCountIs("AWS::XRay::SamplingRule", observability.samplingRules().size());
        observability.samplingRules()
                .forEach(rule -> template.hasResourceProperties("AWS::XRay::SamplingRule", Map.of("SamplingRule", Match.objectLike(Map.of(
                        "RuleName", rule.ruleName(),
                        "Priority", rule.priority(),
                        "URLPath", rule.urlPath(),
                        "FixedRate", rule.fixedRate(),
                        "ReservoirSize", rule.reservoirSize(),
                        "Host", wildcard,
                        "HTTPMethod", wildcard,
                        "ServiceName", wildcard,
                        "ServiceType", wildcard,
                        "ResourceARN", wildcard)))));

        var health = observability.samplingRules().getFirst();
        var requests = observability.samplingRules().getLast();
        assertEquals("/health", health.urlPath());
        assertEquals(0.0, health.fixedRate());
        assertEquals("/api/*", requests.urlPath());
        assertEquals(1.0, requests.fixedRate());
        assertTrue(health.priority() < requests.priority(), "the health rule must take priority over the request rule");
    }
}
