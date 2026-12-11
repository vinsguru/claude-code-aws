package com.vinsguru.netflux;

import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;

import java.util.List;
import java.util.Map;

class RegistryStackTest {

    @Test
    void createsOneImmutableRepositoryPerServiceWithoutEnvironmentInName() {
        var config = TestApps.sharedConfig();
        var template = TestApps.template(TestApps.sharedApp(), config.registry().stackId());

        template.resourceCountIs("AWS::ECR::Repository", config.registry().repositories().size());
        config.registry().repositories()
                .forEach(repository -> template.hasResourceProperties("AWS::ECR::Repository", Map.of(
                        "RepositoryName", repository.repositoryName(),
                        "ImageTagMutability", "IMMUTABLE")));
    }

    @Test
    void allowsEnvironmentAccountsToPullAndDescribe() {
        var config = TestApps.sharedConfig();
        var template = TestApps.template(TestApps.sharedApp(), config.registry().stackId());

        template.hasResourceProperties("AWS::ECR::Repository", Map.of(
                "RepositoryPolicyText", Map.of("Statement", List.of(Match.objectLike(Map.of(
                        "Action", List.of("ecr:BatchGetImage", "ecr:GetDownloadUrlForLayer", "ecr:DescribeImages"),
                        "Effect", "Allow"))))));
        template.hasResource("AWS::ECR::Repository", Map.of("DeletionPolicy", "Delete"));
    }
}
