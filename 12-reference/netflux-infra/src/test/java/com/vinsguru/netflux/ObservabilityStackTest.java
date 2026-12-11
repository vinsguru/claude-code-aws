package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ObservabilityStackTest {

    private final AppConfig config = TestApps.devConfig();

    @Test
    void overviewShowsEveryServiceTheApiAndLinksToEachServiceDashboard() {
        var observability = config.observability();
        var template = TestApps.template(TestApps.devApp(), observability.stackId());

        template.resourceCountIs("AWS::CloudWatch::Dashboard", 1);
        template.hasResourceProperties("AWS::CloudWatch::Dashboard", Map.of(
                "DashboardName", observability.overviewDashboardName()));

        var body = template.toJSON().toString();
        config.services()
                .forEach(service -> {
                    assertTrue(body.contains(service.dashboardName()), service.dashboardName());
                    assertTrue(body.contains(String.format("\"Service\",\"%s\"", service.name())), service.name());
                    assertTrue(body.contains(String.format("\"ServiceName\",\"%s\"", service.serviceName())), service.serviceName());
                });
        List.of("Latency", "Fault", "Error", "p99", "SampleCount", "CPUUtilization", "MemoryUtilization",
                        "AWS/ApiGateway", "4xx", "5xx", "IntegrationLatency", "application-signals:services",
                        "\"label\":\"Percent\"", "\"label\":\"Milliseconds\"", "\"label\":\"Count\"")
                .forEach(fragment -> assertTrue(body.contains(fragment), fragment));
    }
}
