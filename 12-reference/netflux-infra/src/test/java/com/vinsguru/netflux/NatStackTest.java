package com.vinsguru.netflux;

import org.junit.jupiter.api.Test;

import java.util.Map;

class NatStackTest {

    @Test
    void createsOneNatGatewayRoutedFromEveryAppSubnet() {
        var config = TestApps.devConfig();
        var template = TestApps.template(TestApps.devApp(), config.nat().stackId());

        template.resourceCountIs("AWS::EC2::NatGateway", 1);
        template.resourceCountIs("AWS::EC2::EIP", 1);
        template.resourceCountIs("AWS::EC2::Route", config.network().availabilityZones().size());
        template.allResourcesProperties("AWS::EC2::Route", Map.of(
                "DestinationCidrBlock", config.nat().destinationCidr()));
    }
}
