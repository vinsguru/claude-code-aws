package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.NetworkConfig;
import com.vinsguru.netflux.config.ServiceConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.services.ec2.IIpAddresses;
import software.amazon.awscdk.services.ec2.ISecurityGroup;
import software.amazon.awscdk.services.ec2.IVpc;
import software.amazon.awscdk.services.ec2.IpAddresses;
import software.amazon.awscdk.services.ec2.Port;
import software.amazon.awscdk.services.ec2.SecurityGroup;
import software.amazon.awscdk.services.ec2.SubnetConfiguration;
import software.amazon.awscdk.services.ec2.SubnetSelection;
import software.amazon.awscdk.services.ec2.SubnetType;
import software.amazon.awscdk.services.ec2.Vpc;
import software.constructs.Construct;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * VPC with public, app, and database subnet tiers (no NAT), and the security groups of every
 * compute component and the VPC link, with the rules between them.
 */
public class NetworkStack extends Stack {

    private final Vpc vpc;
    private final SubnetSelection appSubnets;
    private final ISecurityGroup vpcLinkSecurityGroup;
    private final Map<String, ISecurityGroup> serviceSecurityGroups;

    public NetworkStack(final Construct scope,
                        final String id,
                        final StackProps props,
                        final AppConfig config) {
        super(scope, id, props);

        var network = config.network();
        this.vpc = createVpc(network, IpAddresses.cidr(network.cidr()));
        this.appSubnets = SubnetSelection.builder()
                .subnetGroupName(network.appSubnetName())
                .build();

        this.vpcLinkSecurityGroup = SecurityGroup.Builder.create(this, network.vpcLinkSecurityGroupConstructId())
                .vpc(vpc)
                .securityGroupName(network.vpcLinkSecurityGroupName())
                .description("API Gateway VPC link")
                .allowAllOutbound(true)
                .build();

        this.serviceSecurityGroups = config.services()
                .stream()
                .collect(Collectors.toUnmodifiableMap(ServiceConfig::name, this::createServiceSecurityGroup));

        config.services()
                .forEach(this::addServiceIngress);

        StackSupport.publish(this, network.vpcIdParameter(), vpc.getVpcId());
        publishAppSubnets(network);
    }

    public IVpc getVpc() {
        return vpc;
    }

    public ISecurityGroup getVpcLinkSecurityGroup() {
        return vpcLinkSecurityGroup;
    }

    public Map<String, ISecurityGroup> getServiceSecurityGroups() {
        return serviceSecurityGroups;
    }

    public SubnetSelection getAppSubnets() {
        return appSubnets;
    }

    private Vpc createVpc(final NetworkConfig network, final IIpAddresses ipAddresses) {
        var created = Vpc.Builder.create(this, network.vpcConstructId())
                .vpcName(network.vpcName())
                .ipAddresses(ipAddresses)
                .availabilityZones(network.availabilityZones())
                .natGateways(0)
                .restrictDefaultSecurityGroup(false)
                .subnetConfiguration(List.of(
                        subnet(network.publicSubnetName(), SubnetType.PUBLIC, network.subnetCidrMask()),
                        subnet(network.appSubnetName(), SubnetType.PRIVATE_ISOLATED, network.subnetCidrMask()),
                        subnet(network.dbSubnetName(), SubnetType.PRIVATE_ISOLATED, network.subnetCidrMask())))
                .build();

        Validations.of(created).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-VPC7")
                .reason("VPC flow logs are out of scope; observability covers the backend services and the API (ADR 001, ADR 002).")
                .build());
        return created;
    }

    private static SubnetConfiguration subnet(final String name, final SubnetType type, final int cidrMask) {
        return SubnetConfiguration.builder()
                .name(name)
                .subnetType(type)
                .cidrMask(cidrMask)
                .build();
    }

    private ISecurityGroup createServiceSecurityGroup(final ServiceConfig service) {
        var group = SecurityGroup.Builder.create(this, service.securityGroupConstructId())
                .vpc(vpc)
                .securityGroupName(service.securityGroupName())
                .description(service.name())
                .allowAllOutbound(true)
                .build();
        StackSupport.publish(this, service.securityGroupIdParameter(), group.getSecurityGroupId());
        return group;
    }

    private void addServiceIngress(final ServiceConfig service) {
        var group = serviceSecurityGroups.get(service.name());
        var port = Port.tcp(service.containerPort());

        group.addIngressRule(vpcLinkSecurityGroup, port, String.format("VPC link to %s", service.name()));
        service.callers()
                .forEach(caller -> group.addIngressRule(
                        serviceSecurityGroups.get(caller),
                        port,
                        String.format("%s to %s", caller, service.name())));
    }

    private void publishAppSubnets(final NetworkConfig network) {
        var subnets = vpc.selectSubnets(appSubnets).getSubnets();
        var parameters = network.appSubnetIdParameters();
        if (subnets.size() != parameters.size()) {
            throw new IllegalStateException(String.format(
                    "Expected %d app subnet parameters, found %d", subnets.size(), parameters.size()));
        }
        IntStream.range(0, subnets.size())
                .forEach(index -> StackSupport.publish(this, parameters.get(index), subnets.get(index).getSubnetId()));
    }
}
