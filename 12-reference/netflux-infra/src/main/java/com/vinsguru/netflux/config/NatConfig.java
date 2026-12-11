package com.vinsguru.netflux.config;

import java.util.List;

public record NatConfig(String stackId,
                        String eipConstructId,
                        String eipName,
                        String gatewayConstructId,
                        String gatewayName,
                        String destinationCidr,
                        List<String> routeConstructIds) {
}
