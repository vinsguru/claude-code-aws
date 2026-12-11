package com.vinsguru.netflux.config;

public record ScalingConfig(int minCapacity,
                            int maxCapacity,
                            int cpuTargetPercent,
                            String policyConstructId) {
}
