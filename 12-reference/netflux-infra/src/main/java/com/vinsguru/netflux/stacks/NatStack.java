package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.NatConfig;
import software.amazon.awscdk.CfnTag;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.ec2.CfnEIP;
import software.amazon.awscdk.services.ec2.CfnNatGateway;
import software.amazon.awscdk.services.ec2.CfnRoute;
import software.amazon.awscdk.services.ec2.ISubnet;
import software.amazon.awscdk.services.ec2.IVpc;
import software.amazon.awscdk.services.ec2.SubnetSelection;
import software.constructs.Construct;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The single NAT gateway, shared by every app subnet, in its own stack so it can be created
 * and destroyed on its own. It is the only egress path from the VPC.
 */
public class NatStack extends Stack {

    private static final String NAME_TAG = "Name";
    private static final int NAT_GATEWAY_COUNT = 1;

    public NatStack(final Construct scope,
                    final String id,
                    final StackProps props,
                    final NatConfig config,
                    final IVpc vpc,
                    final SubnetSelection appSubnets) {
        super(scope, id, props);

        var eip = CfnEIP.Builder.create(this, config.eipConstructId())
                .domain("vpc")
                .tags(List.of(nameTag(config.eipName())))
                .build();

        var publicSubnet = vpc.getPublicSubnets()
                .stream()
                .limit(NAT_GATEWAY_COUNT)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The VPC has no public subnet for the NAT gateway"));

        var natGateway = CfnNatGateway.Builder.create(this, config.gatewayConstructId())
                .subnetId(publicSubnet.getSubnetId())
                .allocationId(eip.getAttrAllocationId())
                .tags(List.of(nameTag(config.gatewayName())))
                .build();

        var subnets = vpc.selectSubnets(appSubnets).getSubnets();
        var routeIds = config.routeConstructIds();
        if (subnets.size() != routeIds.size()) {
            throw new IllegalStateException(String.format(
                    "Expected %d NAT route construct IDs, found %d", subnets.size(), routeIds.size()));
        }
        IntStream.range(0, subnets.size())
                .forEach(index -> addRoute(routeIds.get(index), subnets.get(index), config, natGateway));
    }

    private void addRoute(final String constructId,
                          final ISubnet subnet,
                          final NatConfig config,
                          final CfnNatGateway natGateway) {
        CfnRoute.Builder.create(this, constructId)
                .routeTableId(subnet.getRouteTable().getRouteTableId())
                .destinationCidrBlock(config.destinationCidr())
                .natGatewayId(natGateway.getAttrNatGatewayId())
                .build();
    }

    private static CfnTag nameTag(final String value) {
        return CfnTag.builder()
                .key(NAME_TAG)
                .value(value)
                .build();
    }
}
