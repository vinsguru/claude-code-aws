package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.ParameterConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.Aws;
import software.amazon.awscdk.CfnElement;
import software.amazon.awscdk.Fn;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.customresources.Provider;
import software.amazon.awscdk.services.lambda.Runtime;
import software.amazon.awscdk.services.lambda.RuntimeFamily;
import software.amazon.awscdk.services.logs.LogGroup;
import software.amazon.awscdk.services.logs.RetentionDays;
import software.amazon.awscdk.services.ssm.StringParameter;
import software.constructs.Construct;
import software.constructs.IConstruct;

import java.util.List;
import java.util.Objects;

/**
 * Helpers shared by the stacks that own a custom resource Lambda or a secret.
 */
final class StackSupport {

    static final String LAMBDA_PROJECT_ROOT = "src/main/lambda";
    static final String LAMBDA_LOCK_FILE = "src/main/lambda/package-lock.json";

    private static final String BASIC_EXECUTION_FINDING =
            "AwsSolutions-IAM4[Policy::arn:<AWS::Partition>:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole]";

    private StackSupport() {
    }

    /**
     * Appends the stack GUID (the last segment of the stack ID) to a secret path, so a
     * redeploy after teardown never collides with a secret pending deletion.
     */
    static String secretName(final String prefix) {
        var stackGuid = Fn.select(2, Fn.split("/", Aws.STACK_ID));
        return Fn.join("-", List.of(prefix, stackGuid));
    }

    static Runtime runtime(final AppConfig config) {
        return new Runtime(config.lambdaRuntime(), RuntimeFamily.NODEJS);
    }

    static LogGroup logGroup(final Construct scope,
                             final String constructId,
                             final String name,
                             final AppConfig config) {
        return LogGroup.Builder.create(scope, constructId)
                .logGroupName(name)
                .retention(RetentionDays.valueOf(config.logRetention()))
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();
    }

    static void publish(final Construct scope, final ParameterConfig parameter, final String value) {
        StringParameter.Builder.create(scope, parameter.constructId())
                .parameterName(parameter.name())
                .stringValue(value)
                .build();
    }

    static void acknowledgeBasicExecution(final IConstruct function) {
        Validations.of(function).acknowledge(Acknowledgment.builder()
                .id(BASIC_EXECUTION_FINDING)
                .reason("The AWS managed basic execution policy only grants writing to the function's CloudWatch Logs.")
                .build());
    }

    /**
     * Acknowledges the wildcard findings that CDK's own grant methods produce on a policy whose
     * every statement is scoped to one resource.
     */
    static void acknowledgeGrantWildcards(final IConstruct grantee, final String reason, final List<String> findings) {
        var validations = Validations.of(grantee);
        findings.forEach(finding -> validations.acknowledge(Acknowledgment.builder()
                .id(String.format("AwsSolutions-IAM5[%s]", finding))
                .reason(reason)
                .build()));
    }

    static String logicalId(final IConstruct construct) {
        var element = (CfnElement) Objects.requireNonNull(construct.getNode().getDefaultChild());
        return (String) Stack.of(construct).resolve(element.getLogicalId());
    }

    static void acknowledgeProvider(final Provider provider, final IConstruct handler) {
        acknowledgeBasicExecution(provider);
        acknowledgeGrantWildcards(provider,
                "The CDK custom resource framework may invoke only its own handler function and its versions.",
                List.of(String.format("Resource::<%s.Arn>:*", logicalId(handler))));
        Validations.of(provider).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-L1")
                .reason("The CDK custom resource framework function's runtime is set by CDK, not by this project.")
                .build());
    }

    static void acknowledgeDistribution(final IConstruct distribution) {
        var validations = Validations.of(distribution);
        validations.acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-CFR1")
                .reason("Netflux has no geo restriction requirement.")
                .build());
        validations.acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-CFR2")
                .reason("Project constraints forbid attaching AWS WAF to a CloudFront distribution.")
                .build());
        validations.acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-CFR3")
                .reason("CloudFront access logs are out of scope; observability covers the backend services and the API (ADR 001, ADR 002).")
                .build());
        validations.acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-CFR4")
                .reason("Project constraints require the default *.cloudfront.net certificate, whose minimum TLS version can't be raised.")
                .build());
    }
}
