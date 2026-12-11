package com.vinsguru.netflux.config;

public record FunctionConfig(String functionConstructId,
                             String functionName,
                             String securityGroupConstructId,
                             String securityGroupName,
                             String logsConstructId,
                             String logGroupName,
                             String providerConstructId,
                             String providerFunctionName,
                             String providerLogsConstructId,
                             String providerLogGroupName,
                             String resourceConstructId,
                             int timeoutSeconds,
                             int memoryMiB) {
}
