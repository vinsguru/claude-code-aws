package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class ComputeStackTest {

    private final AppConfig config = TestApps.devConfig();

    @Test
    void createsClusterWithoutContainerInsightsAndPrivateNamespace() {
        var template = TestApps.template(TestApps.devApp(), config.compute().stackId());

        template.hasResourceProperties("AWS::ECS::Cluster", Map.of(
                "ClusterName", config.compute().clusterName(),
                "ClusterSettings", List.of(Map.of("Name", "containerInsights", "Value", "disabled"))));
        template.hasResourceProperties("AWS::ServiceDiscovery::PrivateDnsNamespace", Map.of(
                "Name", config.compute().namespaceName()));
        config.compute().serviceUrlParameters()
                .forEach(url -> template.hasResourceProperties("AWS::SSM::Parameter", Map.of(
                        "Name", url.name(),
                        "Value", url.value())));
    }
}
