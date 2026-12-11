package com.vinsguru.netflux.config;

import java.util.List;

public record NetworkConfig(String stackId,
                            String vpcConstructId,
                            String vpcName,
                            String cidr,
                            List<String> availabilityZones,
                            int subnetCidrMask,
                            String publicSubnetName,
                            String appSubnetName,
                            String dbSubnetName,
                            String vpcLinkSecurityGroupConstructId,
                            String vpcLinkSecurityGroupName,
                            ParameterConfig vpcIdParameter,
                            List<ParameterConfig> appSubnetIdParameters) {
}
