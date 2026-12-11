package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;

import java.util.List;
import java.util.Map;

class EdgeStackTest {

    // AWS managed policy IDs: CachingDisabled and AllViewerExceptHostHeader.
    private static final String CACHING_DISABLED = "4135ea2d-6df8-44a3-9df3-4b5a84be39ad";
    private static final String ALL_VIEWER_EXCEPT_HOST_HEADER = "b689b0a8-53d0-40ab-baf2-68738e2966ac";

    private final AppConfig config = TestApps.devConfig();

    @Test
    void servesSiteAndForwardsApiWithCachingDisabled() {
        var template = TestApps.template(TestApps.devApp(), config.edge().stackId());

        template.hasResourceProperties("AWS::CloudFront::Distribution", Map.of(
                "DistributionConfig", Match.objectLike(Map.of(
                        "DefaultRootObject", config.edge().defaultRootObject(),
                        "WebACLId", Match.absent(),
                        "Aliases", Match.absent(),
                        "CacheBehaviors", List.of(Match.objectLike(Map.of(
                                "PathPattern", config.edge().apiPathPattern(),
                                "CachePolicyId", CACHING_DISABLED,
                                "OriginRequestPolicyId", ALL_VIEWER_EXCEPT_HOST_HEADER,
                                "AllowedMethods", Match.arrayWith(List.of("PUT", "PATCH", "POST", "DELETE"))))),
                        "Origins", Match.arrayWith(List.of(Match.objectLike(Map.of(
                                "CustomOriginConfig", Match.objectLike(Map.of("OriginProtocolPolicy", "https-only"))))))))));
        template.resourceCountIs("AWS::CloudFront::OriginAccessControl", 1);
        template.hasResource("AWS::S3::Bucket", Map.of("DeletionPolicy", "Delete"));
    }

    @Test
    void siteReleaseRoleCanSyncAndInvalidateOnly() {
        var template = TestApps.template(TestApps.devApp(), config.edge().stackId());

        template.hasResourceProperties("AWS::IAM::Role", Map.of(
                "RoleName", config.edge().releaseRoleName(),
                "AssumeRolePolicyDocument", Match.objectLike(Map.of("Statement", List.of(Match.objectLike(Map.of(
                        "Condition", Map.of("StringEquals", Map.of(
                                "token.actions.githubusercontent.com:sub", config.github().oidcSubject(),
                                "token.actions.githubusercontent.com:aud", config.github().oidcAudience())))))))));
        template.hasResourceProperties("AWS::IAM::Policy", Map.of(
                "PolicyDocument", Match.objectLike(Map.of("Statement", Match.arrayWith(List.of(
                        Match.objectLike(Map.of("Action", "cloudfront:CreateInvalidation")),
                        Match.objectLike(Map.of(
                                "Action", "cloudformation:DescribeStacks",
                                "Resource", Map.of("Ref", "AWS::StackId")))))))));
        template.hasOutput(config.edge().bucketOutputId(), Map.of("Value", Match.anyValue()));
        template.hasOutput(config.edge().distributionOutputId(), Map.of("Value", Match.anyValue()));
    }
}
