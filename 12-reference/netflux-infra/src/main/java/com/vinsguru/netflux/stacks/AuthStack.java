package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.FunctionConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.CustomResource;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.customresources.Provider;
import software.amazon.awscdk.services.cloudfront.Distribution;
import software.amazon.awscdk.services.cloudfront.BehaviorOptions;
import software.amazon.awscdk.services.cloudfront.ViewerProtocolPolicy;
import software.amazon.awscdk.services.cloudfront.origins.S3BucketOrigin;
import software.amazon.awscdk.services.lambda.nodejs.NodejsFunction;
import software.amazon.awscdk.services.s3.BlockPublicAccess;
import software.amazon.awscdk.services.s3.Bucket;
import software.amazon.awscdk.services.s3.BucketEncryption;
import software.amazon.awscdk.services.secretsmanager.Secret;
import software.constructs.Construct;

import java.util.List;
import java.util.Map;

/**
 * JWT issuer: the private JWKS bucket behind its own CloudFront distribution, the signing key
 * secret, and the custom resource that generates the key on the first deploy only.
 */
public class AuthStack extends Stack {

    private static final String KEY_FUNCTION_ENTRY = "src/main/lambda/signing-key/index.js";

    private final String issuer;

    public AuthStack(final Construct scope,
                     final String id,
                     final StackProps props,
                     final AppConfig config) {
        super(scope, id, props);

        var auth = config.auth();

        var bucket = Bucket.Builder.create(this, auth.jwksBucketConstructId())
                .blockPublicAccess(BlockPublicAccess.BLOCK_ALL)
                .encryption(BucketEncryption.S3_MANAGED)
                .enforceSsl(true)
                .versioned(false)
                .autoDeleteObjects(false)
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();
        Validations.of(bucket).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-S1")
                .reason("Holds two public key documents written only by the signing key custom resource; access logs are out of scope (logs only for services).")
                .build());

        var distribution = Distribution.Builder.create(this, auth.jwksDistributionConstructId())
                .comment(auth.jwksDistributionComment())
                .defaultBehavior(BehaviorOptions.builder()
                        .origin(S3BucketOrigin.withOriginAccessControl(bucket))
                        .viewerProtocolPolicy(ViewerProtocolPolicy.HTTPS_ONLY)
                        .build())
                .build();
        StackSupport.acknowledgeDistribution(distribution);

        this.issuer = String.format("https://%s", distribution.getDistributionDomainName());

        var signingKeySecret = Secret.Builder.create(this, auth.signingKeySecretConstructId())
                .secretName(StackSupport.secretName(auth.signingKeySecretNamePrefix()))
                .description("user-service JWT signing key (private_key, kid), written by the signing key custom resource")
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();
        Validations.of(signingKeySecret).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-SMG4")
                .reason("Signing key rotation is out of scope (ADR 001); the key is generated once and never rotated by infra.")
                .build());

        var keyFunction = createKeyFunction(auth.keyFunction(), config);
        signingKeySecret.grantRead(keyFunction);
        signingKeySecret.grantWrite(keyFunction);
        bucket.grantPut(keyFunction);
        StackSupport.acknowledgeGrantWildcards(keyFunction,
                "CDK's bucket grant; it writes only the two JWKS documents to the JWKS bucket.",
                List.of("Action::s3:Abort*", String.format("Resource::<%s.Arn>/*", StackSupport.logicalId(bucket))));

        var provider = Provider.Builder.create(this, auth.keyFunction().providerConstructId())
                .onEventHandler(keyFunction)
                .providerFunctionName(auth.keyFunction().providerFunctionName())
                .logGroup(StackSupport.logGroup(this, auth.keyFunction().providerLogsConstructId(),
                        auth.keyFunction().providerLogGroupName(), config))
                .build();
        StackSupport.acknowledgeProvider(provider, keyFunction);

        var keyResource = CustomResource.Builder.create(this, auth.keyFunction().resourceConstructId())
                .serviceToken(provider.getServiceToken())
                .properties(Map.of(
                        "SecretArn", signingKeySecret.getSecretArn(),
                        "BucketName", bucket.getBucketName(),
                        "Issuer", issuer))
                .build();
        keyResource.getNode().addDependency(distribution);

        StackSupport.publish(this, auth.issuerParameter(), issuer);
        StackSupport.publish(this, auth.audienceParameter(), auth.audience());
        StackSupport.publish(this, auth.signingKeySecretArnParameter(), signingKeySecret.getSecretArn());
    }

    public String getIssuer() {
        return issuer;
    }

    private NodejsFunction createKeyFunction(final FunctionConfig function, final AppConfig config) {
        var created = NodejsFunction.Builder.create(this, function.functionConstructId())
                .functionName(function.functionName())
                .entry(KEY_FUNCTION_ENTRY)
                .projectRoot(StackSupport.LAMBDA_PROJECT_ROOT)
                .depsLockFilePath(StackSupport.LAMBDA_LOCK_FILE)
                .runtime(StackSupport.runtime(config))
                .timeout(Duration.seconds(function.timeoutSeconds()))
                .memorySize(function.memoryMiB())
                .logGroup(StackSupport.logGroup(this, function.logsConstructId(), function.logGroupName(), config))
                .build();
        StackSupport.acknowledgeBasicExecution(created);
        return created;
    }
}
