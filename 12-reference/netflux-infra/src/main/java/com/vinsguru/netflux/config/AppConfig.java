package com.vinsguru.netflux.config;

import java.util.List;

public record AppConfig(String environment,
                        String account,
                        String region,
                        String logRetention,
                        String lambdaRuntime,
                        String bootstrapVersionParameter,
                        GithubConfig github,
                        NetworkConfig network,
                        NatConfig nat,
                        AuthConfig auth,
                        DatabaseConfig database,
                        ComputeConfig compute,
                        ApiConfig api,
                        EdgeConfig edge,
                        ObservabilityConfig observability,
                        List<ServiceConfig> services) {
}
