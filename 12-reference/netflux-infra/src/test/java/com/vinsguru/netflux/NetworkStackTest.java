package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;

import java.util.Map;

class NetworkStackTest {

    private final AppConfig config = TestApps.devConfig();

    @Test
    void createsVpcWithoutNatAcrossConfiguredAzs() {
        var template = TestApps.template(TestApps.devApp(), config.network().stackId());

        template.resourceCountIs("AWS::EC2::VPC", 1);
        template.resourceCountIs("AWS::EC2::NatGateway", 0);
        template.resourceCountIs("AWS::EC2::VPCEndpoint", 0);
        template.resourceCountIs("AWS::EC2::Subnet", 3 * config.network().availabilityZones().size());
        template.hasResourceProperties("AWS::EC2::VPC", Map.of("CidrBlock", config.network().cidr()));
    }

    @Test
    void letsVpcLinkAndCallersReachServicesOnContainerPort() {
        var template = TestApps.template(TestApps.devApp(), config.network().stackId());

        config.services()
                .forEach(service -> template.hasResourceProperties("AWS::EC2::SecurityGroup", Map.of(
                        "GroupName", service.securityGroupName())));
        config.services()
                .forEach(service -> template.hasResourceProperties("AWS::EC2::SecurityGroupIngress", Map.of(
                        "Description", String.format("VPC link to %s", service.name()),
                        "FromPort", service.containerPort(),
                        "ToPort", service.containerPort())));
        template.hasResourceProperties("AWS::EC2::SecurityGroupIngress", Map.of(
                "Description", "recommendation-service to movie-service"));
        template.hasResourceProperties("AWS::EC2::SecurityGroupIngress", Map.of(
                "Description", "recommendation-service to user-service"));
        template.resourcePropertiesCountIs("AWS::EC2::SecurityGroupIngress", Map.of(
                "Description", Match.stringLikeRegexp("to recommendation-service$")), 1);
    }

    @Test
    void publishesPlatformValuesForServiceStacks() {
        var template = TestApps.template(TestApps.devApp(), config.network().stackId());

        template.hasResourceProperties("AWS::SSM::Parameter", Map.of(
                "Name", config.network().vpcIdParameter().name(), "Type", "String"));
        config.network().appSubnetIdParameters()
                .forEach(parameter -> template.hasResourceProperties("AWS::SSM::Parameter", Map.of("Name", parameter.name())));
        config.services()
                .forEach(service -> template.hasResourceProperties("AWS::SSM::Parameter", Map.of(
                        "Name", service.securityGroupIdParameter().name())));
    }
}
