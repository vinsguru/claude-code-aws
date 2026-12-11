package com.vinsguru.netflux.config;

import java.util.List;

public record ComputeConfig(String stackId,
                            String clusterConstructId,
                            String clusterName,
                            String namespaceConstructId,
                            String namespaceName,
                            ParameterConfig clusterNameParameter,
                            ParameterConfig clusterArnParameter,
                            ParameterConfig namespaceIdParameter,
                            ParameterConfig namespaceArnParameter,
                            ParameterConfig namespaceNameParameter,
                            List<ServiceUrlParameterConfig> serviceUrlParameters) {
}
