package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.CfnOutput;
import software.amazon.awscdk.Fn;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.services.apigatewayv2.IHttpApi;
import software.amazon.awscdk.services.cloudfront.AllowedMethods;
import software.amazon.awscdk.services.cloudfront.BehaviorOptions;
import software.amazon.awscdk.services.cloudfront.CachePolicy;
import software.amazon.awscdk.services.cloudfront.Distribution;
import software.amazon.awscdk.services.cloudfront.OriginProtocolPolicy;
import software.amazon.awscdk.services.cloudfront.OriginRequestPolicy;
import software.amazon.awscdk.services.cloudfront.ViewerProtocolPolicy;
import software.amazon.awscdk.services.cloudfront.origins.HttpOrigin;
import software.amazon.awscdk.services.cloudfront.origins.S3BucketOrigin;
import software.amazon.awscdk.services.iam.Effect;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.amazon.awscdk.services.iam.Role;
import software.amazon.awscdk.services.s3.BlockPublicAccess;
import software.amazon.awscdk.services.s3.Bucket;
import software.amazon.awscdk.services.s3.BucketEncryption;
import software.constructs.Construct;

import java.util.List;
import java.util.Map;

/**
 * The single front door: one CloudFront distribution serving the site bucket, and /api/* to
 * the HTTP API with caching off. Also the site's release role.
 */
public class EdgeStack extends Stack {

    public EdgeStack(final Construct scope,
                     final String id,
                     final StackProps props,
                     final AppConfig config,
                     final IHttpApi httpApi) {
        super(scope, id, props);

        var edge = config.edge();

        var siteBucket = Bucket.Builder.create(this, edge.siteBucketConstructId())
                .blockPublicAccess(BlockPublicAccess.BLOCK_ALL)
                .encryption(BucketEncryption.S3_MANAGED)
                .enforceSsl(true)
                .versioned(false)
                .autoDeleteObjects(false)
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();
        Validations.of(siteBucket).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-S1")
                .reason("Holds the static frontend build written only by the site release role; access logs are out of scope (logs only for services).")
                .build());

        // The API endpoint is https://{api-id}.execute-api.{region}.amazonaws.com; CloudFront needs the host.
        var apiDomain = Fn.select(2, Fn.split("/", httpApi.getApiEndpoint()));

        var distribution = Distribution.Builder.create(this, edge.distributionConstructId())
                .comment(edge.distributionComment())
                .defaultRootObject(edge.defaultRootObject())
                .defaultBehavior(BehaviorOptions.builder()
                        .origin(S3BucketOrigin.withOriginAccessControl(siteBucket))
                        .viewerProtocolPolicy(ViewerProtocolPolicy.REDIRECT_TO_HTTPS)
                        .build())
                .additionalBehaviors(Map.of(edge.apiPathPattern(), BehaviorOptions.builder()
                        .origin(HttpOrigin.Builder.create(apiDomain)
                                .protocolPolicy(OriginProtocolPolicy.HTTPS_ONLY)
                                .build())
                        .viewerProtocolPolicy(ViewerProtocolPolicy.HTTPS_ONLY)
                        .allowedMethods(AllowedMethods.ALLOW_ALL)
                        .cachePolicy(CachePolicy.CACHING_DISABLED)
                        .originRequestPolicy(OriginRequestPolicy.ALL_VIEWER_EXCEPT_HOST_HEADER)
                        .build()))
                .build();
        StackSupport.acknowledgeDistribution(distribution);

        var releaseRole = Role.Builder.create(this, edge.releaseRoleConstructId())
                .roleName(edge.releaseRoleName())
                .assumedBy(ServiceStack.githubPrincipal(config.github()))
                .description(String.format("Release role for the frontend, assumed by the app repo's %s workflow", config.environment()))
                .build();
        siteBucket.grantReadWrite(releaseRole);
        siteBucket.grantDelete(releaseRole);
        distribution.grantCreateInvalidation(releaseRole);
        releaseRole.addToPolicy(PolicyStatement.Builder.create()
                .effect(Effect.ALLOW)
                .actions(List.of("cloudformation:DescribeStacks"))
                .resources(List.of(getStackId()))
                .build());
        StackSupport.acknowledgeGrantWildcards(releaseRole,
                "CDK's bucket grants for syncing the build; every action is scoped to the site bucket only.",
                List.of("Action::s3:GetObject*", "Action::s3:GetBucket*", "Action::s3:List*", "Action::s3:DeleteObject*",
                        "Action::s3:Abort*", String.format("Resource::<%s.Arn>/*", StackSupport.logicalId(siteBucket))));

        CfnOutput.Builder.create(this, edge.bucketOutputId())
                .value(siteBucket.getBucketName())
                .description("Site bucket the release workflow syncs the frontend build to")
                .build();
        CfnOutput.Builder.create(this, edge.distributionOutputId())
                .value(distribution.getDistributionId())
                .description("Site distribution the release workflow invalidates")
                .build();
        CfnOutput.Builder.create(this, edge.domainOutputId())
                .value(distribution.getDistributionDomainName())
                .description("Netflux public domain")
                .build();
    }
}
