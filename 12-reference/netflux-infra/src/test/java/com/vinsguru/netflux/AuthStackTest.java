package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;

import java.util.List;
import java.util.Map;

class AuthStackTest {

    private final AppConfig config = TestApps.devConfig();

    @Test
    void servesJwksFromPrivateBucketThroughItsOwnDistribution() {
        var template = TestApps.template(TestApps.devApp(), config.auth().stackId());

        template.resourceCountIs("AWS::S3::Bucket", 1);
        template.hasResourceProperties("AWS::S3::Bucket", Map.of(
                "PublicAccessBlockConfiguration", Map.of(
                        "BlockPublicAcls", true,
                        "BlockPublicPolicy", true,
                        "IgnorePublicAcls", true,
                        "RestrictPublicBuckets", true)));
        template.hasResource("AWS::S3::Bucket", Map.of("DeletionPolicy", "Delete"));
        template.resourceCountIs("AWS::CloudFront::OriginAccessControl", 1);
        template.hasResourceProperties("AWS::CloudFront::Distribution", Map.of(
                "DistributionConfig", Match.objectLike(Map.of(
                        "Comment", config.auth().jwksDistributionComment(),
                        "WebACLId", Match.absent(),
                        "Aliases", Match.absent()))));
    }

    @Test
    void generatesSigningKeyOnceIntoItsSecret() {
        var template = TestApps.template(TestApps.devApp(), config.auth().stackId());

        template.hasResourceProperties("AWS::SecretsManager::Secret", Map.of(
                "Name", Map.of("Fn::Join", List.of("-", List.of(
                        config.auth().signingKeySecretNamePrefix(),
                        Match.anyValue())))));
        template.hasResource("AWS::SecretsManager::Secret", Map.of("DeletionPolicy", "Delete"));
        template.hasResourceProperties("AWS::CloudFormation::CustomResource", Map.of(
                "SecretArn", Match.anyValue(),
                "BucketName", Match.anyValue(),
                "Issuer", Match.anyValue()));
        template.hasResourceProperties("AWS::Lambda::Function", Map.of(
                "FunctionName", config.auth().keyFunction().functionName(),
                "Runtime", config.lambdaRuntime(),
                "VpcConfig", Match.absent()));
        template.hasResourceProperties("AWS::Logs::LogGroup", Map.of(
                "LogGroupName", config.auth().keyFunction().logGroupName(),
                "RetentionInDays", 7));
    }

    @Test
    void publishesIssuerAndAudience() {
        var template = TestApps.template(TestApps.devApp(), config.auth().stackId());

        template.hasResourceProperties("AWS::SSM::Parameter", Map.of(
                "Name", config.auth().issuerParameter().name(),
                "Value", Map.of("Fn::Join", List.of("", List.of("https://", Match.anyValue())))));
        template.hasResourceProperties("AWS::SSM::Parameter", Map.of(
                "Name", config.auth().audienceParameter().name(),
                "Value", config.auth().audience()));
        template.hasResourceProperties("AWS::SSM::Parameter", Map.of(
                "Name", config.auth().signingKeySecretArnParameter().name()));
    }
}
