package com.vinsguru.netflux.config;

import java.util.List;

public record ServiceApiConfig(String integrationConstructId,
                               String importedDiscoveryConstructId,
                               List<RouteConfig> protectedRoutes,
                               String publicIntegrationConstructId,
                               List<RouteConfig> publicRoutes) {
}
