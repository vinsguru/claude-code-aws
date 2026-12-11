package com.vinsguru.netflux.config;

public record EdgeConfig(String stackId,
                         String siteBucketConstructId,
                         String distributionConstructId,
                         String distributionComment,
                         String defaultRootObject,
                         String apiPathPattern,
                         String releaseRoleConstructId,
                         String releaseRoleName,
                         String bucketOutputId,
                         String distributionOutputId,
                         String domainOutputId) {
}
