package com.vinsguru.netflux.config;

public record AuthConfig(String stackId,
                         String audience,
                         String jwksBucketConstructId,
                         String jwksDistributionConstructId,
                         String jwksDistributionComment,
                         String signingKeySecretConstructId,
                         String signingKeySecretNamePrefix,
                         FunctionConfig keyFunction,
                         ParameterConfig issuerParameter,
                         ParameterConfig audienceParameter,
                         ParameterConfig signingKeySecretArnParameter) {
}
