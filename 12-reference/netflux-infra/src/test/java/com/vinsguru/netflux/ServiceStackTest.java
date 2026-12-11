package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.ServiceConfig;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import software.amazon.awscdk.assertions.Match;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceStackTest {

    private static final AppConfig CONFIG = TestApps.devConfig();

    static Stream<ServiceConfig> services() {
        return CONFIG.services().stream();
    }

    @ParameterizedTest
    @MethodSource("services")
    void runsArmTaskWithSecretsHealthCheckAndLogs(final ServiceConfig service) {
        var template = TestApps.template(TestApps.devApp(), service.stackId());

        template.hasResourceProperties("AWS::ECS::TaskDefinition", Map.of(
                "Family", service.taskFamily(),
                "Cpu", String.valueOf(service.cpu()),
                "Memory", String.valueOf(service.memoryMiB()),
                "RuntimePlatform", Map.of("CpuArchitecture", "ARM64", "OperatingSystemFamily", "LINUX"),
                "ContainerDefinitions", Match.arrayWith(List.of(Match.objectLike(Map.of(
                        "Name", service.containerName(),
                        "PortMappings", List.of(Match.objectLike(Map.of("ContainerPort", service.containerPort()))),
                        "StopTimeout", service.stopTimeoutSeconds(),
                        "Secrets", Match.arrayWith(service.environmentSecrets()
                                .stream()
                                .map(secret -> Match.objectLike(Map.of("Name", secret.variable())))
                                .toList()),
                        "HealthCheck", Match.objectLike(Map.of("StartPeriod", service.health().startPeriodSeconds())),
                        "LogConfiguration", Match.objectLike(Map.of("LogDriver", "awslogs"))))))));
        template.hasResourceProperties("AWS::Logs::LogGroup", Map.of(
                "LogGroupName", service.logGroupName(),
                "RetentionInDays", 7));
    }

    @ParameterizedTest
    @MethodSource("services")
    void instrumentsTheAppWithAdotAndACloudWatchAgentSidecar(final ServiceConfig service) {
        var template = TestApps.template(TestApps.devApp(), service.stackId());
        var instrumentation = CONFIG.observability().instrumentation();
        var mount = List.of(Map.of(
                "SourceVolume", instrumentation.volumeName(),
                "ContainerPath", instrumentation.mountPath(),
                "ReadOnly", false));

        var appEnvironment = Stream.concat(
                        instrumentation.environment().entrySet()
                                .stream()
                                .map(entry -> Map.of("Name", entry.getKey(), "Value", entry.getValue())),
                        Stream.of(Map.of(
                                "Name", instrumentation.resourceAttributesVariable(),
                                "Value", String.format("service.name=%s,deployment.environment=%s", service.name(), CONFIG.environment()))))
                .toList();

        template.hasResourceProperties("AWS::ECS::TaskDefinition", Map.of(
                "Cpu", String.valueOf(service.cpu()),
                "Memory", String.valueOf(service.memoryMiB()),
                "Volumes", List.of(Map.of("Name", instrumentation.volumeName())),
                "ContainerDefinitions", Match.arrayWith(List.of(
                        Match.objectLike(Map.of(
                                "Name", instrumentation.initContainerName(),
                                "Image", instrumentation.initImage(),
                                "Essential", false,
                                "Command", instrumentation.initCommand(),
                                "MountPoints", mount,
                                "LogConfiguration", Match.objectLike(Map.of("LogDriver", "awslogs")))),
                        Match.objectLike(Map.of(
                                "Name", instrumentation.agentContainerName(),
                                "Image", instrumentation.agentImage(),
                                "Essential", false,
                                "Environment", List.of(Map.of(
                                        "Name", instrumentation.agentConfigVariable(),
                                        "Value", Match.serializedJson(Match.objectLike(Map.of(
                                                "logs", Map.of("metrics_collected", Map.of("application_signals", Map.of("rules", List.of(Map.of(
                                                        "rule_name", "drop-health-checks",
                                                        "selectors", List.of(Map.of(
                                                                "dimension", "Operation",
                                                                "match", String.format("GET %s", service.health().path()))),
                                                        "action", "drop"))))),
                                                "traces", Map.of("traces_collected", Map.of("application_signals", Map.of()))))))),
                                "LogConfiguration", Match.objectLike(Map.of("LogDriver", "awslogs")))),
                        Match.objectLike(Map.of(
                                "Name", service.containerName(),
                                "Environment", appEnvironment,
                                "MountPoints", mount,
                                "DependsOn", List.of(
                                        Map.of("ContainerName", instrumentation.initContainerName(), "Condition", "SUCCESS"),
                                        Map.of("ContainerName", instrumentation.agentContainerName(), "Condition", "START"))))))));
        template.hasResourceProperties("AWS::Logs::LogGroup", Map.of(
                "LogGroupName", service.agentLogGroupName(),
                "RetentionInDays", 7));
        template.hasResource("AWS::Logs::LogGroup", Map.of(
                "Properties", Map.of("LogGroupName", service.agentLogGroupName(), "RetentionInDays", 7, "Tags", Match.anyValue()),
                "DeletionPolicy", "Delete"));
        template.hasResourceProperties("AWS::IAM::Role", Map.of(
                "RoleName", service.taskRoleName(),
                "ManagedPolicyArns", List.of(Map.of("Fn::Join", List.of("", List.of(
                        "arn:", Map.of("Ref", "AWS::Partition"),
                        String.format(":iam::aws:policy/%s", instrumentation.agentManagedPolicy())))))));
    }

    @ParameterizedTest
    @MethodSource("services")
    void dashboardShowsPerOperationAndDependencyMetricsRuntimeAndEcs(final ServiceConfig service) {
        var template = TestApps.template(TestApps.devApp(), service.stackId());

        template.resourceCountIs("AWS::CloudWatch::Dashboard", 1);
        var dashboard = template.findResources("AWS::CloudWatch::Dashboard").values()
                .stream()
                .findFirst()
                .orElseThrow();
        assertTrue(dashboard.toString().contains(service.dashboardName()));

        var body = template.toJSON().toString();
        List.of("{ApplicationSignals,Environment,Operation,Service}",
                        "{ApplicationSignals,Environment,RemoteOperation,RemoteService,Service}",
                        "JVMMemoryHeapUsed", "JVMGCDuration", "JVMThreadCount",
                        "CPUUtilization", "MemoryUtilization",
                        CONFIG.observability().overviewDashboardName())
                .forEach(fragment -> assertTrue(body.contains(fragment), fragment));
    }

    @ParameterizedTest
    @MethodSource("services")
    void startsWithZeroTasksUntilAnImageIsReleased(final ServiceConfig service) {
        var template = TestApps.template(TestApps.devApp(), service.stackId());

        template.hasParameter(service.imageTagParameterId(), Map.of(
                "Type", "String",
                "Default", service.imageTagNone()));
        template.hasCondition(service.conditionConstructId(), Map.of(
                "Fn::Equals", List.of(Map.of("Ref", service.imageTagParameterId()), service.imageTagNone())));
        template.hasResourceProperties("AWS::ECS::Service", Map.of(
                "ServiceName", service.serviceName(),
                "DesiredCount", Map.of("Fn::If", List.of(service.conditionConstructId(), 0, Map.of("Ref", "AWS::NoValue"))),
                "DeploymentConfiguration", Match.objectLike(Map.of(
                        "MinimumHealthyPercent", 100,
                        "DeploymentCircuitBreaker", Map.of("Enable", true, "Rollback", true))),
                "NetworkConfiguration", Map.of("AwsvpcConfiguration", Match.objectLike(Map.of("AssignPublicIp", "DISABLED")))));
        template.hasResourceProperties("AWS::ApplicationAutoScaling::ScalableTarget", Map.of(
                "MinCapacity", Map.of("Fn::If", List.of(service.conditionConstructId(), 0, service.scaling().minCapacity())),
                "MaxCapacity", service.scaling().maxCapacity()));
        template.hasResourceProperties("AWS::ApplicationAutoScaling::ScalingPolicy", Map.of(
                "TargetTrackingScalingPolicyConfiguration", Match.objectLike(Map.of(
                        "TargetValue", service.scaling().cpuTargetPercent()))));
    }

    @ParameterizedTest
    @MethodSource("services")
    void registersSrvAndARecordsWithCustomHealthCheck(final ServiceConfig service) {
        var template = TestApps.template(TestApps.devApp(), service.stackId());

        template.hasResourceProperties("AWS::ServiceDiscovery::Service", Map.of(
                "Name", service.name(),
                "DnsConfig", Match.objectLike(Map.of("DnsRecords", List.of(
                        Map.of("Type", "SRV", "TTL", service.dnsTtlSeconds()),
                        Map.of("Type", "A", "TTL", service.dnsTtlSeconds())))),
                "HealthCheckCustomConfig", Map.of("FailureThreshold", 1)));
        template.hasResourceProperties("AWS::ECS::Service", Map.of(
                "ServiceRegistries", List.of(Match.objectLike(Map.of(
                        "ContainerName", service.containerName(),
                        "ContainerPort", service.containerPort())))));
        template.hasResourceProperties("AWS::SSM::Parameter", Map.of("Name", service.discoveryArnParameter().name()));
        template.hasResourceProperties("AWS::SSM::Parameter", Map.of("Name", service.discoveryIdParameter().name()));
    }

    @ParameterizedTest
    @MethodSource("services")
    void releaseRoleTrustsOnlyTheExactSubjectAndNeverPassesRoles(final ServiceConfig service) {
        var template = TestApps.template(TestApps.devApp(), service.stackId());

        template.hasResourceProperties("AWS::IAM::Role", Map.of(
                "RoleName", service.releaseRoleName(),
                "AssumeRolePolicyDocument", Match.objectLike(Map.of("Statement", List.of(Match.objectLike(Map.of(
                        "Action", "sts:AssumeRoleWithWebIdentity",
                        "Principal", Map.of("Federated", CONFIG.github().oidcProviderArn()),
                        "Condition", Map.of("StringEquals", Map.of(
                                "token.actions.githubusercontent.com:sub", CONFIG.github().oidcSubject(),
                                "token.actions.githubusercontent.com:aud", CONFIG.github().oidcAudience())))))))));
        template.hasResourceProperties("AWS::IAM::Policy", Map.of(
                "PolicyDocument", Match.objectLike(Map.of("Statement", Match.arrayWith(List.of(
                        Match.objectLike(Map.of(
                                "Action", List.of("cloudformation:UpdateStack", "cloudformation:DescribeStacks"),
                                "Resource", Map.of("Ref", "AWS::StackId"))),
                        Match.objectLike(Map.of("Action", "ecr:DescribeImages")),
                        Match.objectLike(Map.of("Action", "ssm:GetParameters"))))))));

        var json = template.toJSON().toString();
        assertTrue(!json.contains("iam:PassRole"));
        template.hasOutput(service.imageTagOutputId(), Map.of("Value", service.imageTagParameterId()));
        template.hasOutput(service.repositoryUriOutputId(), Map.of("Value", Match.anyValue()));
    }
}
