package com.vinsguru.netflux;

import org.junit.jupiter.api.Test;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.assertions.Template;

class ProjectConstraintsTest {

    @Test
    void noStackCreatesVpcEndpointsWafOrRoute53() {
        TestApps.devApp().getNode().getChildren()
                .stream()
                .filter(Stack.class::isInstance)
                .map(Stack.class::cast)
                .map(Template::fromStack)
                .forEach(template -> {
                    template.resourceCountIs("AWS::EC2::VPCEndpoint", 0);
                    template.resourceCountIs("AWS::WAFv2::WebACL", 0);
                    template.resourceCountIs("AWS::Route53::HostedZone", 0);
                    template.resourceCountIs("AWS::Route53::RecordSet", 0);
                });
    }
}
